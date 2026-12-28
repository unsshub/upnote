package com.personal.notes.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class PushStatus {
    APPLIED,
    ALREADY_APPLIED,
    CONFLICT,
    MERGED_CANONICAL,
}

@Serializable
data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val expiresAtEpochSec: Long,
)

@Serializable
data class SyncNotebookRecord(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("parent_id") val parentId: String? = null,
    val name: String,
    @SerialName("cover_color") val coverColor: String = "#3654D1",
    @SerialName("cover_image_remote_path") val coverImageRemotePath: String? = null,
    val icon: String = "book",
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("deleted_at") val deletedAtEpochMs: Long? = null,
    val version: Int = 1,
    val baseVersion: Int = 0,
    val clientMutationId: String? = null,
    val isPending: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SyncNoteRecord(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    val title: String = "",
    @SerialName("content_markdown") val contentMarkdown: String = "",
    val excerpt: String = "",
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("is_quick_access") val isQuickAccess: Boolean = false,
    @SerialName("has_todos") val hasTodos: Boolean = false,
    @SerialName("is_done") val isDone: Boolean = false,
    @SerialName("is_trashed") val isTrashed: Boolean = false,
    @SerialName("trashed_at") val trashedAtEpochMs: Long? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("deleted_at") val deletedAtEpochMs: Long? = null,
    val version: Int = 1,
    val baseVersion: Int = 0,
    val clientMutationId: String? = null,
    val isPending: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SyncNoteNotebookLink(
    @SerialName("note_id") val noteId: String,
    @SerialName("notebook_id") val notebookId: String,
)

@Serializable
data class SyncTagRecord(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    val name: String,
    @SerialName("is_hidden_in_sidebar") val isHiddenInSidebar: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("deleted_at") val deletedAtEpochMs: Long? = null,
    val version: Int = 1,
    val baseVersion: Int = 0,
    val clientMutationId: String? = null,
    val isPending: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SyncReminderRecord(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("note_id") val noteId: String? = null,
    val title: String,
    @SerialName("trigger_at") val triggerAtEpochMs: Long,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("fired_at_android") val firedAtAndroidEpochMs: Long? = null,
    @SerialName("fired_at_desktop") val firedAtDesktopEpochMs: Long? = null,
    @SerialName("snoozed_until") val snoozedUntilEpochMs: Long? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("deleted_at") val deletedAtEpochMs: Long? = null,
    val version: Int = 1,
    val baseVersion: Int = 0,
    val clientMutationId: String? = null,
    val isPending: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SyncAttachmentRecord(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("note_id") val noteId: String? = null,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String = "image/jpeg",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    val sha256: String = "",
    @SerialName("storage_path") val storagePath: String? = null,
    @SerialName("local_path") val localPath: String? = null,
    @SerialName("upload_state") val uploadState: String = "PENDING", // PENDING, UPLOADING, SYNCED, FAILED
    @SerialName("upload_error") val uploadError: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("deleted_at") val deletedAtEpochMs: Long? = null,
    val version: Int = 1,
    val baseVersion: Int = 0,
    val clientMutationId: String? = null,
    val isPending: Boolean = true,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

data class PushResult<T>(
    val status: PushStatus,
    val serverRow: T?,
)

data class PullChangesPage(
    val nextSeq: Long,
    val hasMore: Boolean,
    val notebooks: List<SyncNotebookRecord> = emptyList(),
    val notes: List<SyncNoteRecord> = emptyList(),
    val noteNotebooks: List<SyncNoteNotebookLink> = emptyList(),
    val tags: List<SyncTagRecord> = emptyList(),
    val reminders: List<SyncReminderRecord> = emptyList(),
    val attachments: List<SyncAttachmentRecord> = emptyList(),
)

data class SyncSummary(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val conflictCount: Int = 0,
    val bootstrapPerformed: Boolean = false,
    val error: String? = null,
)
