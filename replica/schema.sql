-- Folio Notes (Android + Linux Desktop + Supabase Postgres sync)
-- Target: Supabase Postgres 15+
-- Access model: Row Level Security (RLS) on every table using auth.uid()
-- Sync guarantees:
--   1. Monotonic per-user server change cursor (sync_change_log.seq) serialized with pg_advisory_xact_lock
--   2. Idempotent pushes via sync_applied_mutations(user_id, mutation_id)
--   3. Optimistic concurrency (base_version) so conflicts are never silently overwritten
--   4. Tombstone deletes (is_deleted + deleted_at) so deletions sync and remain recoverable
--   5. Zero service_role key required on clients (all RPCs are security invoker + RLS)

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
create table if not exists profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text not null,
  display_name text,
  last_synced_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

drop trigger if exists profiles_set_updated_at on profiles;
create trigger profiles_set_updated_at
  before update on profiles
  for each row execute function set_updated_at();

alter table profiles enable row level security;

drop policy if exists "profiles_select_own" on profiles;
create policy "profiles_select_own" on profiles
  for select using (auth.uid() = id);
drop policy if exists "profiles_insert_own" on profiles;
create policy "profiles_insert_own" on profiles
  for insert with check (auth.uid() = id);
drop policy if exists "profiles_update_own" on profiles;
create policy "profiles_update_own" on profiles
  for update using (auth.uid() = id) with check (auth.uid() = id);

-- ---------------------------------------------------------------------------
-- 2. notebooks (self-referencing tree for nested sub-notebooks)
-- ---------------------------------------------------------------------------
create table if not exists notebooks (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  parent_id uuid references notebooks(id) on delete set null,
  name text not null check (length(trim(name)) > 0),
  cover_color text not null default '#3654D1',
  cover_image_remote_path text,
  icon text default 'book',
  sort_order integer not null default 0,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  version integer not null default 1 check (version >= 1),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint notebooks_no_self_parent check (parent_id is null or parent_id <> id),
  constraint notebooks_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create index if not exists notebooks_user_id_idx on notebooks (user_id);
create index if not exists notebooks_parent_id_idx on notebooks (parent_id);
create index if not exists notebooks_user_updated_idx on notebooks (user_id, updated_at desc);

drop trigger if exists notebooks_set_updated_at on notebooks;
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

drop trigger if exists notebooks_prevent_cycle on notebooks;
create trigger notebooks_prevent_cycle
  before insert or update of parent_id on notebooks
  for each row execute function prevent_notebook_cycle();

alter table notebooks enable row level security;

drop policy if exists "notebooks_all_own" on notebooks;
create policy "notebooks_all_own" on notebooks
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 3. notes
-- ---------------------------------------------------------------------------
create table if not exists notes (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null default '',
  content_markdown text not null default '',
  excerpt text not null default '',
  is_pinned boolean not null default false,
  is_quick_access boolean not null default false,
  has_todos boolean not null default false,
  is_done boolean not null default false,
  is_trashed boolean not null default false,
  trashed_at timestamptz,
  is_deleted boolean not null default false,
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

create index if not exists notes_user_updated_idx on notes (user_id, updated_at desc);
create index if not exists notes_user_created_idx on notes (user_id, created_at desc);
create index if not exists notes_user_active_idx on notes (user_id, is_trashed, is_deleted, is_pinned desc, updated_at desc);
create index if not exists notes_user_quick_access_idx on notes (user_id, is_quick_access) where is_quick_access = true and is_trashed = false and is_deleted = false;
create index if not exists notes_user_todos_idx on notes (user_id, has_todos) where has_todos = true and is_trashed = false and is_deleted = false;

drop trigger if exists notes_set_updated_at on notes;
create trigger notes_set_updated_at
  before update on notes
  for each row execute function set_updated_at();

alter table notes enable row level security;

drop policy if exists "notes_all_own" on notes;
create policy "notes_all_own" on notes
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 4. note_notebooks (many-to-many)
-- ---------------------------------------------------------------------------
create table if not exists note_notebooks (
  note_id uuid not null references notes(id) on delete cascade,
  notebook_id uuid not null references notebooks(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (note_id, notebook_id)
);

create index if not exists note_notebooks_notebook_id_idx on note_notebooks (notebook_id);
create index if not exists note_notebooks_user_id_idx on note_notebooks (user_id);

alter table note_notebooks enable row level security;

drop policy if exists "note_notebooks_all_own" on note_notebooks;
create policy "note_notebooks_all_own" on note_notebooks
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 5. tags (case-insensitive unique per user)
-- ---------------------------------------------------------------------------
create table if not exists tags (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null check (length(trim(name)) > 0),
  is_hidden_in_sidebar boolean not null default false,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  version integer not null default 1 check (version >= 1),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint tags_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create unique index if not exists tags_user_lower_name_uidx on tags (user_id, lower(name)) where is_deleted = false;
create index if not exists tags_user_updated_idx on tags (user_id, updated_at desc);

drop trigger if exists tags_set_updated_at on tags;
create trigger tags_set_updated_at
  before update on tags
  for each row execute function set_updated_at();

alter table tags enable row level security;

drop policy if exists "tags_all_own" on tags;
create policy "tags_all_own" on tags
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 6. note_tags (derived from inline #tags inside note content)
-- ---------------------------------------------------------------------------
create table if not exists note_tags (
  note_id uuid not null references notes(id) on delete cascade,
  tag_id uuid not null references tags(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (note_id, tag_id)
);

create index if not exists note_tags_tag_id_idx on note_tags (tag_id);
create index if not exists note_tags_user_id_idx on note_tags (user_id);

alter table note_tags enable row level security;

drop policy if exists "note_tags_all_own" on note_tags;
create policy "note_tags_all_own" on note_tags
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 7. note_links (derived from [[internal links]])
-- ---------------------------------------------------------------------------
create table if not exists note_links (
  source_note_id uuid not null references notes(id) on delete cascade,
  target_note_id uuid not null references notes(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (source_note_id, target_note_id),
  constraint note_links_no_self_link check (source_note_id <> target_note_id)
);

create index if not exists note_links_target_note_id_idx on note_links (target_note_id);
create index if not exists note_links_user_id_idx on note_links (user_id);

alter table note_links enable row level security;

drop policy if exists "note_links_all_own" on note_links;
create policy "note_links_all_own" on note_links
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 8. reminders (synced between Android & Linux Desktop; Realtime enabled)
-- ---------------------------------------------------------------------------
create table if not exists reminders (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  note_id uuid references notes(id) on delete set null,
  title text not null check (length(trim(title)) > 0),
  trigger_at timestamptz not null,
  is_completed boolean not null default false,
  fired_at_android timestamptz,
  fired_at_desktop timestamptz,
  snoozed_until timestamptz,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  version integer not null default 1 check (version >= 1),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint reminders_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create index if not exists reminders_user_trigger_idx on reminders (user_id, trigger_at) where is_completed = false and is_deleted = false;
create index if not exists reminders_note_id_idx on reminders (note_id);

drop trigger if exists reminders_set_updated_at on reminders;
create trigger reminders_set_updated_at
  before update on reminders
  for each row execute function set_updated_at();

alter table reminders enable row level security;

drop policy if exists "reminders_all_own" on reminders;
create policy "reminders_all_own" on reminders
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 9. attachments (notebook covers & future note attachments in folio-media bucket)
-- ---------------------------------------------------------------------------
create table if not exists attachments (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  note_id uuid references notes(id) on delete set null,
  file_name text not null,
  mime_type text not null,
  size_bytes bigint not null default 0,
  sha256 text not null,
  storage_path text not null,
  is_deleted boolean not null default false,
  deleted_at timestamptz,
  version integer not null default 1 check (version >= 1),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint attachments_deleted_at_consistent check (
    (is_deleted = false and deleted_at is null) or
    (is_deleted = true and deleted_at is not null)
  )
);

create index if not exists attachments_user_note_idx on attachments (user_id, note_id);

drop trigger if exists attachments_set_updated_at on attachments;
create trigger attachments_set_updated_at
  before update on attachments
  for each row execute function set_updated_at();

alter table attachments enable row level security;

drop policy if exists "attachments_all_own" on attachments;
create policy "attachments_all_own" on attachments
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 10. user_preferences
-- ---------------------------------------------------------------------------
create table if not exists user_preferences (
  user_id uuid primary key references auth.users(id) on delete cascade,
  theme_mode text not null default 'system'
    check (theme_mode in ('system', 'light', 'dark')),
  accent_color text not null default '#3654D1',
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

drop trigger if exists user_preferences_set_updated_at on user_preferences;
create trigger user_preferences_set_updated_at
  before update on user_preferences
  for each row execute function set_updated_at();

alter table user_preferences enable row level security;

drop policy if exists "user_preferences_all_own" on user_preferences;
create policy "user_preferences_all_own" on user_preferences
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 11. Sync Infrastructure: Monotonic Change Cursor & Idempotency Log
-- ---------------------------------------------------------------------------
create table if not exists sync_change_log (
  seq bigserial primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  entity_type text not null check (entity_type in ('notebook', 'note', 'tag', 'reminder', 'attachment', 'preferences')),
  entity_id uuid not null,
  changed_at timestamptz not null default now()
);

create index if not exists sync_change_log_user_seq_idx on sync_change_log (user_id, seq asc);

alter table sync_change_log enable row level security;

drop policy if exists "sync_change_log_all_own" on sync_change_log;
create policy "sync_change_log_all_own" on sync_change_log
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

create table if not exists sync_applied_mutations (
  user_id uuid not null references auth.users(id) on delete cascade,
  mutation_id uuid not null,
  entity_type text not null,
  entity_id uuid not null,
  result_version integer not null,
  applied_at timestamptz not null default now(),
  primary key (user_id, mutation_id)
);

alter table sync_applied_mutations enable row level security;

drop policy if exists "sync_applied_mutations_all_own" on sync_applied_mutations;
create policy "sync_applied_mutations_all_own" on sync_applied_mutations
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- ---------------------------------------------------------------------------
-- 12. Idempotent, Advisory-Locked Push RPCs
-- ---------------------------------------------------------------------------

-- Push Notebook
create or replace function push_notebook(
  p_id uuid,
  p_mutation_id uuid,
  p_base_version integer,
  p_parent_id uuid,
  p_name text,
  p_cover_color text,
  p_cover_image_remote_path text,
  p_icon text,
  p_sort_order integer,
  p_is_deleted boolean,
  p_deleted_at timestamptz
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  existing_mut sync_applied_mutations%rowtype;
  existing_row notebooks%rowtype;
  saved_row notebooks%rowtype;
begin
  if uid is null then raise exception 'Not authenticated'; end if;
  perform pg_advisory_xact_lock(hashtext(uid::text));

  select * into existing_mut from sync_applied_mutations
    where user_id = uid and mutation_id = p_mutation_id;
  if found then
    select * into saved_row from notebooks where id = p_id and user_id = uid;
    return jsonb_build_object('status', 'ALREADY_APPLIED', 'server_row', to_jsonb(saved_row));
  end if;

  select * into existing_row from notebooks where id = p_id and user_id = uid;
  if found then
    if existing_row.version <> p_base_version then
      return jsonb_build_object('status', 'CONFLICT', 'server_row', to_jsonb(existing_row));
    end if;
    update notebooks set
      parent_id = p_parent_id,
      name = p_name,
      cover_color = p_cover_color,
      cover_image_remote_path = p_cover_image_remote_path,
      icon = p_icon,
      sort_order = p_sort_order,
      is_deleted = p_is_deleted,
      deleted_at = case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      version = existing_row.version + 1
    where id = p_id and user_id = uid
    returning * into saved_row;
  else
    insert into notebooks (
      id, user_id, parent_id, name, cover_color, cover_image_remote_path,
      icon, sort_order, is_deleted, deleted_at, version
    ) values (
      p_id, uid, p_parent_id, p_name, p_cover_color, p_cover_image_remote_path,
      p_icon, p_sort_order, p_is_deleted,
      case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      1
    ) returning * into saved_row;
  end if;

  insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
    values (uid, p_mutation_id, 'notebook', saved_row.id, saved_row.version);
  insert into sync_change_log (user_id, entity_type, entity_id)
    values (uid, 'notebook', saved_row.id);

  return jsonb_build_object('status', 'APPLIED', 'server_row', to_jsonb(saved_row));
end;
$$;

-- Push Note (including notebook memberships)
create or replace function push_note(
  p_id uuid,
  p_mutation_id uuid,
  p_base_version integer,
  p_title text,
  p_content_markdown text,
  p_excerpt text,
  p_is_pinned boolean,
  p_is_quick_access boolean,
  p_has_todos boolean,
  p_is_trashed boolean,
  p_trashed_at timestamptz,
  p_is_deleted boolean,
  p_deleted_at timestamptz,
  p_notebook_ids uuid[],
  p_is_done boolean default false
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  existing_mut sync_applied_mutations%rowtype;
  existing_row notes%rowtype;
  saved_row notes%rowtype;
  nb_id uuid;
begin
  if uid is null then raise exception 'Not authenticated'; end if;
  perform pg_advisory_xact_lock(hashtext(uid::text));

  select * into existing_mut from sync_applied_mutations
    where user_id = uid and mutation_id = p_mutation_id;
  if found then
    select * into saved_row from notes where id = p_id and user_id = uid;
    return jsonb_build_object('status', 'ALREADY_APPLIED', 'server_row', to_jsonb(saved_row));
  end if;

  select * into existing_row from notes where id = p_id and user_id = uid;
  if found then
    if existing_row.version <> p_base_version then
      return jsonb_build_object('status', 'CONFLICT', 'server_row', to_jsonb(existing_row));
    end if;
    update notes set
      title = p_title,
      content_markdown = p_content_markdown,
      excerpt = p_excerpt,
      is_pinned = p_is_pinned,
      is_quick_access = p_is_quick_access,
      has_todos = p_has_todos,
      is_done = coalesce(p_is_done, false),
      is_trashed = p_is_trashed,
      trashed_at = case when p_is_trashed then coalesce(p_trashed_at, now()) else null end,
      is_deleted = p_is_deleted,
      deleted_at = case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      version = existing_row.version + 1
    where id = p_id and user_id = uid
    returning * into saved_row;
  else
    insert into notes (
      id, user_id, title, content_markdown, excerpt,
      is_pinned, is_quick_access, has_todos, is_done,
      is_trashed, trashed_at, is_deleted, deleted_at, version
    ) values (
      p_id, uid, p_title, p_content_markdown, p_excerpt,
      p_is_pinned, p_is_quick_access, p_has_todos, coalesce(p_is_done, false),
      p_is_trashed, case when p_is_trashed then coalesce(p_trashed_at, now()) else null end,
      p_is_deleted, case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      1
    ) returning * into saved_row;
  end if;

  if p_notebook_ids is not null then
    delete from note_notebooks where note_id = saved_row.id and user_id = uid;
    foreach nb_id in array p_notebook_ids loop
      if exists (select 1 from notebooks where id = nb_id and user_id = uid) then
        insert into note_notebooks (note_id, notebook_id, user_id)
          values (saved_row.id, nb_id, uid)
          on conflict do nothing;
      end if;
    end loop;
  end if;

  insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
    values (uid, p_mutation_id, 'note', saved_row.id, saved_row.version);
  insert into sync_change_log (user_id, entity_type, entity_id)
    values (uid, 'note', saved_row.id);

  return jsonb_build_object('status', 'APPLIED', 'server_row', to_jsonb(saved_row));
end;
$$;

-- Push Tag (handles canonical merge on lower(name) collision)
create or replace function push_tag(
  p_id uuid,
  p_mutation_id uuid,
  p_base_version integer,
  p_name text,
  p_is_hidden_in_sidebar boolean,
  p_is_deleted boolean,
  p_deleted_at timestamptz
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  existing_mut sync_applied_mutations%rowtype;
  existing_row tags%rowtype;
  same_name_row tags%rowtype;
  saved_row tags%rowtype;
begin
  if uid is null then raise exception 'Not authenticated'; end if;
  perform pg_advisory_xact_lock(hashtext(uid::text));

  select * into existing_mut from sync_applied_mutations
    where user_id = uid and mutation_id = p_mutation_id;
  if found then
    select * into saved_row from tags where id = existing_mut.entity_id and user_id = uid;
    return jsonb_build_object('status', 'ALREADY_APPLIED', 'server_row', to_jsonb(saved_row));
  end if;

  select * into existing_row from tags where id = p_id and user_id = uid;
  if found then
    if existing_row.version <> p_base_version then
      return jsonb_build_object('status', 'CONFLICT', 'server_row', to_jsonb(existing_row));
    end if;
    update tags set
      name = p_name,
      is_hidden_in_sidebar = p_is_hidden_in_sidebar,
      is_deleted = p_is_deleted,
      deleted_at = case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      version = existing_row.version + 1
    where id = p_id and user_id = uid
    returning * into saved_row;
  else
    -- If another device created the same tag name offline with a different UUID, return canonical tag for merge
    select * into same_name_row from tags
      where user_id = uid and lower(name) = lower(p_name) and is_deleted = false
      limit 1;
    if found then
      insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
        values (uid, p_mutation_id, 'tag', same_name_row.id, same_name_row.version);
      return jsonb_build_object('status', 'MERGED_CANONICAL', 'server_row', to_jsonb(same_name_row));
    end if;

    insert into tags (
      id, user_id, name, is_hidden_in_sidebar, is_deleted, deleted_at, version
    ) values (
      p_id, uid, p_name, p_is_hidden_in_sidebar, p_is_deleted,
      case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      1
    ) returning * into saved_row;
  end if;

  insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
    values (uid, p_mutation_id, 'tag', saved_row.id, saved_row.version);
  insert into sync_change_log (user_id, entity_type, entity_id)
    values (uid, 'tag', saved_row.id);

  return jsonb_build_object('status', 'APPLIED', 'server_row', to_jsonb(saved_row));
end;
$$;

-- Push Reminder
create or replace function push_reminder(
  p_id uuid,
  p_mutation_id uuid,
  p_base_version integer,
  p_note_id uuid,
  p_title text,
  p_trigger_at timestamptz,
  p_is_completed boolean,
  p_fired_at_android timestamptz,
  p_fired_at_desktop timestamptz,
  p_snoozed_until timestamptz,
  p_is_deleted boolean,
  p_deleted_at timestamptz
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  existing_mut sync_applied_mutations%rowtype;
  existing_row reminders%rowtype;
  saved_row reminders%rowtype;
begin
  if uid is null then raise exception 'Not authenticated'; end if;
  perform pg_advisory_xact_lock(hashtext(uid::text));

  select * into existing_mut from sync_applied_mutations
    where user_id = uid and mutation_id = p_mutation_id;
  if found then
    select * into saved_row from reminders where id = p_id and user_id = uid;
    return jsonb_build_object('status', 'ALREADY_APPLIED', 'server_row', to_jsonb(saved_row));
  end if;

  select * into existing_row from reminders where id = p_id and user_id = uid;
  if found then
    if existing_row.version <> p_base_version then
      return jsonb_build_object('status', 'CONFLICT', 'server_row', to_jsonb(existing_row));
    end if;
    update reminders set
      note_id = p_note_id,
      title = p_title,
      trigger_at = p_trigger_at,
      is_completed = p_is_completed,
      fired_at_android = coalesce(p_fired_at_android, existing_row.fired_at_android),
      fired_at_desktop = coalesce(p_fired_at_desktop, existing_row.fired_at_desktop),
      snoozed_until = p_snoozed_until,
      is_deleted = p_is_deleted,
      deleted_at = case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      version = existing_row.version + 1
    where id = p_id and user_id = uid
    returning * into saved_row;
  else
    insert into reminders (
      id, user_id, note_id, title, trigger_at, is_completed,
      fired_at_android, fired_at_desktop, snoozed_until,
      is_deleted, deleted_at, version
    ) values (
      p_id, uid, p_note_id, p_title, p_trigger_at, p_is_completed,
      p_fired_at_android, p_fired_at_desktop, p_snoozed_until,
      p_is_deleted, case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      1
    ) returning * into saved_row;
  end if;

  insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
    values (uid, p_mutation_id, 'reminder', saved_row.id, saved_row.version);
  insert into sync_change_log (user_id, entity_type, entity_id)
    values (uid, 'reminder', saved_row.id);

  return jsonb_build_object('status', 'APPLIED', 'server_row', to_jsonb(saved_row));
end;
$$;

-- Push Attachment (idempotent + advisory-locked metadata sync for folio-media files)
create or replace function push_attachment(
  p_id uuid,
  p_mutation_id uuid,
  p_base_version integer,
  p_note_id uuid,
  p_file_name text,
  p_mime_type text,
  p_size_bytes bigint,
  p_sha256 text,
  p_storage_path text,
  p_is_deleted boolean,
  p_deleted_at timestamptz
)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  existing_mut sync_applied_mutations%rowtype;
  existing_row attachments%rowtype;
  saved_row attachments%rowtype;
begin
  if uid is null then raise exception 'Not authenticated'; end if;
  perform pg_advisory_xact_lock(hashtext(uid::text));

  select * into existing_mut from sync_applied_mutations
    where user_id = uid and mutation_id = p_mutation_id;
  if found then
    select * into saved_row from attachments where id = p_id and user_id = uid;
    return jsonb_build_object('status', 'ALREADY_APPLIED', 'server_row', to_jsonb(saved_row));
  end if;

  select * into existing_row from attachments where id = p_id and user_id = uid;
  if found then
    if existing_row.version <> p_base_version then
      return jsonb_build_object('status', 'CONFLICT', 'server_row', to_jsonb(existing_row));
    end if;
    update attachments set
      note_id = p_note_id,
      file_name = p_file_name,
      mime_type = p_mime_type,
      size_bytes = p_size_bytes,
      sha256 = p_sha256,
      storage_path = p_storage_path,
      is_deleted = p_is_deleted,
      deleted_at = case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      version = existing_row.version + 1
    where id = p_id and user_id = uid
    returning * into saved_row;
  else
    insert into attachments (
      id, user_id, note_id, file_name, mime_type, size_bytes,
      sha256, storage_path, is_deleted, deleted_at, version
    ) values (
      p_id, uid, p_note_id, p_file_name, p_mime_type, p_size_bytes,
      p_sha256, p_storage_path, p_is_deleted,
      case when p_is_deleted then coalesce(p_deleted_at, now()) else null end,
      1
    ) returning * into saved_row;
  end if;

  insert into sync_applied_mutations (user_id, mutation_id, entity_type, entity_id, result_version)
    values (uid, p_mutation_id, 'attachment', saved_row.id, saved_row.version);
  insert into sync_change_log (user_id, entity_type, entity_id)
    values (uid, 'attachment', saved_row.id);

  return jsonb_build_object('status', 'APPLIED', 'server_row', to_jsonb(saved_row));
end;
$$;

-- ---------------------------------------------------------------------------
-- 13. Cursor-Based Paginated Pull RPC (no timestamp-only pulling)
-- ---------------------------------------------------------------------------
create or replace function pull_changes(since_seq bigint default 0, page_limit integer default 200)
returns jsonb
language plpgsql
security invoker
as $$
declare
  uid uuid := auth.uid();
  clamped_limit integer := greatest(1, least(coalesce(page_limit, 200), 1000));
  max_seq bigint;
  has_more boolean := false;
  page_rows record;
  nb_ids uuid[] := '{}';
  note_ids uuid[] := '{}';
  tag_ids uuid[] := '{}';
  rem_ids uuid[] := '{}';
  att_ids uuid[] := '{}';
begin
  if uid is null then
    raise exception 'Not authenticated';
  end if;

  -- Shared lock ensures no in-flight write for this user can commit a lower seq after this read
  perform pg_advisory_xact_lock_shared(hashtext(uid::text));

  with page as (
    select seq, entity_type, entity_id
    from sync_change_log
    where user_id = uid and seq > coalesce(since_seq, 0)
    order by seq asc
    limit clamped_limit + 1
  ),
  bounded as (
    select seq, entity_type, entity_id
    from page
    order by seq asc
    limit clamped_limit
  )
  select
    coalesce(max(b.seq), coalesce(since_seq, 0)),
    (select count(*) > clamped_limit from page),
    coalesce(array_agg(distinct b.entity_id) filter (where b.entity_type = 'notebook'), '{}'),
    coalesce(array_agg(distinct b.entity_id) filter (where b.entity_type = 'note'), '{}'),
    coalesce(array_agg(distinct b.entity_id) filter (where b.entity_type = 'tag'), '{}'),
    coalesce(array_agg(distinct b.entity_id) filter (where b.entity_type = 'reminder'), '{}'),
    coalesce(array_agg(distinct b.entity_id) filter (where b.entity_type = 'attachment'), '{}')
  into max_seq, has_more, nb_ids, note_ids, tag_ids, rem_ids, att_ids
  from bounded b;

  return jsonb_build_object(
    'next_seq', max_seq,
    'has_more', has_more,
    'notebooks', coalesce((
      select jsonb_agg(n) from notebooks n where n.user_id = uid and n.id = any(nb_ids)
    ), '[]'::jsonb),
    'notes', coalesce((
      select jsonb_agg(nt) from notes nt where nt.user_id = uid and nt.id = any(note_ids)
    ), '[]'::jsonb),
    'note_notebooks', coalesce((
      select jsonb_agg(nn) from note_notebooks nn where nn.user_id = uid and nn.note_id = any(note_ids)
    ), '[]'::jsonb),
    'tags', coalesce((
      select jsonb_agg(t) from tags t where t.user_id = uid and t.id = any(tag_ids)
    ), '[]'::jsonb),
    'reminders', coalesce((
      select jsonb_agg(r) from reminders r where r.user_id = uid and r.id = any(rem_ids)
    ), '[]'::jsonb),
    'attachments', coalesce((
      select jsonb_agg(a) from attachments a where a.user_id = uid and a.id = any(att_ids)
    ), '[]'::jsonb)
  );
end;
$$;

-- ---------------------------------------------------------------------------
-- 14. Supabase Storage RLS for private bucket 'folio-media'
-- (Run after creating private bucket 'folio-media' in Supabase Dashboard)
-- ---------------------------------------------------------------------------
-- create policy "folio_media_own_objects" on storage.objects
--   for all to authenticated
--   using (bucket_id = 'folio-media' and (storage.foldername(name))[1] = auth.uid()::text)
--   with check (bucket_id = 'folio-media' and (storage.foldername(name))[1] = auth.uid()::text);

-- Enable Supabase Realtime on sync_change_log so open Android & Desktop apps
-- receive instant push signals for notes, notebooks, covers, tags, and reminders:
-- alter publication supabase_realtime add table public.sync_change_log;

-- ---------------------------------------------------------------------------
-- 15. Role Grants (required for security invoker RPCs + RLS on Postgres 15+)
-- ---------------------------------------------------------------------------
grant usage on schema public to authenticated;

grant select, insert, update, delete on table
  public.profiles,
  public.notebooks,
  public.notes,
  public.note_notebooks,
  public.tags,
  public.note_tags,
  public.note_links,
  public.reminders,
  public.attachments,
  public.user_preferences,
  public.sync_change_log,
  public.sync_applied_mutations
to authenticated;

grant usage, select on sequence public.sync_change_log_seq_seq to authenticated;

revoke all on table
  public.profiles,
  public.notebooks,
  public.notes,
  public.note_notebooks,
  public.tags,
  public.note_tags,
  public.note_links,
  public.reminders,
  public.attachments,
  public.user_preferences,
  public.sync_change_log,
  public.sync_applied_mutations
from anon;

grant execute on function
  public.push_notebook(uuid, uuid, integer, uuid, text, text, text, text, integer, boolean, timestamptz),
  public.push_note(uuid, uuid, integer, text, text, text, boolean, boolean, boolean, boolean, timestamptz, boolean, timestamptz, uuid[], boolean),
  public.push_tag(uuid, uuid, integer, text, boolean, boolean, timestamptz),
  public.push_reminder(uuid, uuid, integer, uuid, text, timestamptz, boolean, timestamptz, timestamptz, timestamptz, boolean, timestamptz),
  public.push_attachment(uuid, uuid, integer, uuid, text, text, bigint, text, text, boolean, timestamptz),
  public.pull_changes(bigint, integer)
to authenticated;
