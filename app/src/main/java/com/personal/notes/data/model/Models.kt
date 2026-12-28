package com.personal.notes.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SyncStatus { SYNCED, PENDING, CONFLICT }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class FontFamilyChoice { SANS, SERIF, MONO }
enum class DefaultHeadingStyle { NORMAL, H1, H2, H3 }
enum class CompletedTodoStyle { STRIKETHROUGH, DIMMED, NORMAL }
enum class NoteListLayout { LIST, COMPACT, GRID }
enum class SortField { UPDATED_AT, CREATED_AT, TITLE }
enum class SortDirection { DESC, ASC }

sealed interface NoteFilterScope {
    data object AllNotes : NoteFilterScope
    data object Uncategorized : NoteFilterScope
    data object ToDo : NoteFilterScope
    data object Unsynced : NoteFilterScope
    data object QuickAccess : NoteFilterScope
    data class Notebook(val notebookId: String, val name: String) : NoteFilterScope
    data class Tag(val tagId: String, val name: String) : NoteFilterScope
}

@Entity(
    tableName = "notebooks",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["updated_at"]),
    ],
)
data class NotebookEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
    @ColumnInfo(name = "parent_id") val parentId: String? = null,
    val name: String,
    @ColumnInfo(name = "cover_color") val coverColor: String = "#3654D1",
    @ColumnInfo(name = "cover_image_path") val coverImagePath: String? = null,
    @ColumnInfo(name = "cover_image_remote_path") val coverImageRemotePath: String? = null,
    val icon: String = "book",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.PENDING,
    val version: Int = 1,
    @ColumnInfo(name = "base_version") val baseVersion: Int = 0,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["is_trashed", "is_deleted", "is_pinned", "updated_at"]),
        Index(value = ["is_quick_access"]),
        Index(value = ["has_todos"]),
        Index(value = ["sync_status"]),
    ],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
    val title: String = "",
    @ColumnInfo(name = "content_markdown") val contentMarkdown: String = "",
    val excerpt: String = "",
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "is_quick_access") val isQuickAccess: Boolean = false,
    @ColumnInfo(name = "has_todos") val hasTodos: Boolean = false,
    @ColumnInfo(name = "is_done") val isDone: Boolean = false,
    @ColumnInfo(name = "is_trashed") val isTrashed: Boolean = false,
    @ColumnInfo(name = "trashed_at") val trashedAt: Long? = null,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.PENDING,
    val version: Int = 1,
    @ColumnInfo(name = "base_version") val baseVersion: Int = 0,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Fts4(contentEntity = NoteEntity::class)
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
    val title: String,
    @ColumnInfo(name = "content_markdown") val contentMarkdown: String,
)

@Entity(
    tableName = "note_notebooks",
    primaryKeys = ["note_id", "notebook_id"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebook_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["notebook_id"])],
)
data class NoteNotebookCrossRef(
    @ColumnInfo(name = "note_id") val noteId: String,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name_lower"], unique = true)],
)
data class TagEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
    val name: String,
    @ColumnInfo(name = "name_lower") val nameLower: String = name.lowercase(),
    @ColumnInfo(name = "is_hidden_in_sidebar") val isHiddenInSidebar: Boolean = false,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.PENDING,
    val version: Int = 1,
    @ColumnInfo(name = "base_version") val baseVersion: Int = 0,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["note_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tag_id"])],
)
data class NoteTagCrossRef(
    @ColumnInfo(name = "note_id") val noteId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
)

@Entity(
    tableName = "note_links",
    primaryKeys = ["source_note_id", "target_note_id"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["source_note_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["target_note_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["target_note_id"])],
)
data class NoteLinkCrossRef(
    @ColumnInfo(name = "source_note_id") val sourceNoteId: String,
    @ColumnInfo(name = "target_note_id") val targetNoteId: String,
)

@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["note_id"]),
        Index(value = ["trigger_at"]),
        Index(value = ["sync_status"]),
    ],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
    @ColumnInfo(name = "note_id") val noteId: String? = null,
    val title: String,
    @ColumnInfo(name = "trigger_at") val triggerAt: Long,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "fired_at_android") val firedAtAndroid: Long? = null,
    @ColumnInfo(name = "fired_at_desktop") val firedAtDesktop: Long? = null,
    @ColumnInfo(name = "snoozed_until") val snoozedUntil: Long? = null,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.PENDING,
    val version: Int = 1,
    @ColumnInfo(name = "base_version") val baseVersion: Int = 0,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "attachments",
    indices = [
        Index(value = ["note_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "user_id") val userId: String? = null,
    @ColumnInfo(name = "note_id") val noteId: String? = null,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long = 0L,
    val sha256: String,
    @ColumnInfo(name = "local_path") val localPath: String? = null,
    @ColumnInfo(name = "storage_path") val storagePath: String? = null,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.PENDING,
    val version: Int = 1,
    @ColumnInfo(name = "base_version") val baseVersion: Int = 0,
    @ColumnInfo(name = "client_mutation_id") val clientMutationId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentHex: String = "#3654D1",
    val fontFamily: FontFamilyChoice = FontFamilyChoice.SANS,
    val fontSizeSp: Int = 16,
    val lineSpacing: Float = 1.4f,
    val paragraphSpacing: Float = 1.0f,
    val defaultHeadingStyle: DefaultHeadingStyle = DefaultHeadingStyle.H1,
    val completedTodoStyle: CompletedTodoStyle = CompletedTodoStyle.STRIKETHROUGH,
    val typewriterMode: Boolean = false,
    val largeImages: Boolean = false,
    val noteListLayout: NoteListLayout = NoteListLayout.LIST,
    val sortField: SortField = SortField.UPDATED_AT,
    val sortDirection: SortDirection = SortDirection.DESC,
    val signedInEmail: String? = null,
    val lastSyncedAt: Long? = null,
    val realSyncBootstrapDone: Boolean = false,
    val lastChangeSeq: Long = 0L,
)

data class HeadingTocItem(
    val level: Int,
    val text: String,
    val lineIndex: Int,
    val charOffset: Int,
)

data class NoteStats(
    val words: Int,
    val characters: Int,
    val sentences: Int,
    val paragraphs: Int,
)

data class NotebookTreeNode(
    val notebook: NotebookEntity,
    val depth: Int,
    val noteCount: Int,
    val hasChildren: Boolean,
)

data class TagWithCount(
    val tag: TagEntity,
    val noteCount: Int,
)
