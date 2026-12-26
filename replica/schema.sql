-- UpNote Clone (Android-native + Supabase Postgres sync)
-- Target: Supabase Postgres 15+
-- Access model: Row Level Security (RLS) on every table using auth.uid()
-- Timestamps: timestamptz in UTC everywhere

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------------
-- Helper: automatically maintain updated_at
-- ---------------------------------------------------------------------------
create or replace function set_updated_at()
returns trigger
language plpgsql
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- ---------------------------------------------------------------------------
-- 1. profiles (1:1 with auth.users)
-- ---------------------------------------------------------------------------
create table profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  display_name text,
  last_synced_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create trigger profiles_set_updated_at
  before update on profiles
  for each row execute function set_updated_at();

alter table profiles enable row level security;

create policy "profiles_select_own" on profiles
  for select using (auth.uid() = id);
create policy "profiles_insert_own" on profiles
  for insert with check (auth.uid() = id);
create policy "profiles_update_own" on profiles
  for update using (auth.uid() = id) with check (auth.uid() = id);

-- ---------------------------------------------------------------------------
-- 2. notebooks (self-referencing tree for nested sub-notebooks)
-- ---------------------------------------------------------------------------
create table notebooks (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  parent_id uuid references notebooks(id) on delete set null,
  name text not null check (length(trim(name)) > 0),
  cover_color text not null default '#4A6CF7',
  icon text,
  sort_order integer not null default 0,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint notebooks_no_self_parent check (parent_id is null or parent_id <> id),
  constraint notebooks_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create index notebooks_user_id_idx on notebooks (user_id);
create index notebooks_parent_id_idx on notebooks (parent_id);
create index notebooks_user_updated_idx on notebooks (user_id, updated_at desc);

create trigger notebooks_set_updated_at
  before update on notebooks
  for each row execute function set_updated_at();

-- Prevent circular notebook nesting (e.g., A -> B -> A)
create or replace function prevent_notebook_cycle()
returns trigger
language plpgsql
as $$
declare
  cursor_id uuid := new.parent_id;
  depth int := 0;
begin
  while cursor_id is not null loop
    if cursor_id = new.id then
      raise exception 'Circular notebook hierarchy is not allowed';
    end if;
    depth := depth + 1;
    if depth > 50 then
      raise exception 'Notebook nesting depth limit exceeded';
    end if;
    select parent_id into cursor_id from notebooks where id = cursor_id;
  end loop;
  return new;
end;
$$;

create trigger notebooks_prevent_cycle
  before insert or update of parent_id on notebooks
  for each row execute function prevent_notebook_cycle();

alter table notebooks enable row level security;

create policy "notebooks_all_own" on notebooks
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 3. notes
-- ---------------------------------------------------------------------------
create table notes (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null default '',
  content_markdown text not null default '',
  excerpt text not null default '',
  is_pinned boolean not null default false,
  is_quick_access boolean not null default false,
  has_todos boolean not null default false,
  is_trashed boolean not null default false,
  trashed_at timestamptz,
  is_deleted boolean not null default false, -- tombstone for permanent delete sync
  deleted_at timestamptz,
  version integer not null default 1 check (version >= 1),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint notes_trashed_at_consistent check (
    (is_trashed = false and trashed_at is null) or
    (is_trashed = true and trashed_at is not null)
  ),
  constraint notes_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create index notes_user_updated_idx on notes (user_id, updated_at desc);
create index notes_user_created_idx on notes (user_id, created_at desc);
create index notes_user_active_idx on notes (user_id, is_trashed, is_deleted, is_pinned desc, updated_at desc);
create index notes_user_quick_access_idx on notes (user_id, is_quick_access) where is_quick_access = true and is_trashed = false and is_deleted = false;
create index notes_user_todos_idx on notes (user_id, has_todos) where has_todos = true and is_trashed = false and is_deleted = false;

create trigger notes_set_updated_at
  before update on notes
  for each row execute function set_updated_at();

alter table notes enable row level security;

create policy "notes_all_own" on notes
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 4. note_notebooks (many-to-many: a note can belong to multiple notebooks)
-- ---------------------------------------------------------------------------
create table note_notebooks (
  note_id uuid not null references notes(id) on delete cascade,
  notebook_id uuid not null references notebooks(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (note_id, notebook_id)
);

create index note_notebooks_notebook_id_idx on note_notebooks (notebook_id);
create index note_notebooks_user_id_idx on note_notebooks (user_id);

alter table note_notebooks enable row level security;

create policy "note_notebooks_all_own" on note_notebooks
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 5. tags (case-insensitive unique per user)
-- ---------------------------------------------------------------------------
create table tags (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null check (length(trim(name)) > 0),
  is_hidden_in_sidebar boolean not null default false,
  is_deleted boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create unique index tags_user_lower_name_uidx on tags (user_id, lower(name)) where is_deleted = false;
create index tags_user_updated_idx on tags (user_id, updated_at desc);

create trigger tags_set_updated_at
  before update on tags
  for each row execute function set_updated_at();

alter table tags enable row level security;

create policy "tags_all_own" on tags
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 6. note_tags (derived from inline #tags inside note content)
-- ---------------------------------------------------------------------------
create table note_tags (
  note_id uuid not null references notes(id) on delete cascade,
  tag_id uuid not null references tags(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (note_id, tag_id)
);

create index note_tags_tag_id_idx on note_tags (tag_id);
create index note_tags_user_id_idx on note_tags (user_id);

alter table note_tags enable row level security;

create policy "note_tags_all_own" on note_tags
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 7. note_links (derived from [[internal links]] for bi-directional backlinks)
-- ---------------------------------------------------------------------------
create table note_links (
  source_note_id uuid not null references notes(id) on delete cascade,
  target_note_id uuid not null references notes(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (source_note_id, target_note_id),
  constraint note_links_no_self_link check (source_note_id <> target_note_id)
);

create index note_links_target_note_id_idx on note_links (target_note_id);
create index note_links_user_id_idx on note_links (user_id);

alter table note_links enable row level security;

create policy "note_links_all_own" on note_links
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 8. user_preferences (synced theme, typography, and layout settings)
-- ---------------------------------------------------------------------------
create table user_preferences (
  user_id uuid primary key references auth.users(id) on delete cascade,
  theme_mode text not null default 'system'
    check (theme_mode in ('system', 'light', 'dark')),
  accent_color text not null default '#4A6CF7',
  font_family text not null default 'sans'
    check (font_family in ('sans', 'serif', 'mono')),
  font_size_sp integer not null default 16 check (font_size_sp between 12 and 28),
  line_spacing real not null default 1.4 check (line_spacing between 1.0 and 2.5),
  paragraph_spacing real not null default 1.0 check (paragraph_spacing between 0.5 and 2.5),
  default_heading_style text not null default 'h1'
    check (default_heading_style in ('normal', 'h1', 'h2', 'h3')),
  completed_todo_style text not null default 'strikethrough'
    check (completed_todo_style in ('strikethrough', 'dimmed', 'normal')),
  typewriter_mode_enabled boolean not null default false,
  note_list_layout text not null default 'list'
    check (note_list_layout in ('list', 'compact', 'grid')),
  sort_field text not null default 'updated_at'
    check (sort_field in ('updated_at', 'created_at', 'title')),
  sort_direction text not null default 'desc'
    check (sort_direction in ('asc', 'desc')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create trigger user_preferences_set_updated_at
  before update on user_preferences
  for each row execute function set_updated_at();

alter table user_preferences enable row level security;

create policy "user_preferences_all_own" on user_preferences
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- RPC: pull_changes (delta sync since client's last_synced_at)
-- ---------------------------------------------------------------------------
create or replace function pull_changes(since_ts timestamptz)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  server_now timestamptz := now();
begin
  if uid is null then
    raise exception 'Not authenticated';
  end if;

  return jsonb_build_object(
    'server_time', server_now,
    'notebooks', coalesce((
      select jsonb_agg(n) from notebooks n
      where n.user_id = uid and (since_ts is null or n.updated_at > since_ts)
    ), '[]'::jsonb),
    'notes', coalesce((
      select jsonb_agg(nt) from notes nt
      where nt.user_id = uid and (since_ts is null or nt.updated_at > since_ts)
    ), '[]'::jsonb),
    'tags', coalesce((
      select jsonb_agg(t) from tags t
      where t.user_id = uid and (since_ts is null or t.updated_at > since_ts)
    ), '[]'::jsonb),
    'note_notebooks', coalesce((
      select jsonb_agg(nn) from note_notebooks nn where nn.user_id = uid
    ), '[]'::jsonb),
    'note_tags', coalesce((
      select jsonb_agg(ntg) from note_tags ntg where ntg.user_id = uid
    ), '[]'::jsonb),
    'note_links', coalesce((
      select jsonb_agg(nl) from note_links nl where nl.user_id = uid
    ), '[]'::jsonb),
    'preferences', (
      select to_jsonb(up) from user_preferences up
      where up.user_id = uid and (since_ts is null or up.updated_at > since_ts)
    )
  );
end;
$$;
