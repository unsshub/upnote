package com.personal.notes.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * Pure JVM + Android HTTP client for Supabase Auth + PostgREST RPCs.
 * Uses ONLY the public anon key + authenticated user JWT (NEVER service_role).
 */
class SupabaseHttpSyncBackend(
    private val supabaseUrl: String,
    private val supabaseAnonKey: String,
    private val sessionProvider: suspend () -> SupabaseSession?,
) : SyncRemoteBackend {

    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = supabaseUrl.trimEnd('/')

    suspend fun signInWithPassword(email: String, password: String): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }.toString()
        val response = postJson(
            url = "$baseUrl/auth/v1/token?grant_type=password",
            body = body,
            bearerToken = null,
        )
        parseAuthSession(response, fallbackEmail = email)
    }

    suspend fun signUp(email: String, password: String): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }.toString()
        val response = postJson(
            url = "$baseUrl/auth/v1/signup",
            body = body,
            bearerToken = null,
        )
        parseAuthSession(response, fallbackEmail = email)
    }

    suspend fun refreshSession(refreshToken: String, email: String): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("refresh_token", refreshToken)
        }.toString()
        val response = postJson(
            url = "$baseUrl/auth/v1/token?grant_type=refresh_token",
            body = body,
            bearerToken = null,
        )
        parseAuthSession(response, fallbackEmail = email)
    }

    override suspend fun pushNotebook(
        notebook: SyncNotebookRecord,
        mutationId: String,
    ): PushResult<SyncNotebookRecord> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_id", notebook.id)
            put("p_mutation_id", mutationId)
            put("p_base_version", notebook.baseVersion)
            putNullable("p_parent_id", notebook.parentId)
            put("p_name", notebook.name)
            put("p_cover_color", notebook.coverColor)
            putNullable("p_cover_image_remote_path", notebook.coverImageRemotePath)
            put("p_icon", notebook.icon)
            put("p_sort_order", notebook.sortOrder)
            put("p_is_deleted", notebook.isDeleted)
            putNullable("p_deleted_at", notebook.deletedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
        }
        val obj = callRpc("push_notebook", payload).jsonObject
        val status = PushStatus.valueOf(obj["status"]!!.jsonPrimitive.content)
        val row = obj["server_row"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::parseNotebook)
        PushResult(status, row)
    }

    override suspend fun pushNote(
        note: SyncNoteRecord,
        notebookIds: List<String>,
        mutationId: String,
    ): PushResult<SyncNoteRecord> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_id", note.id)
            put("p_mutation_id", mutationId)
            put("p_base_version", note.baseVersion)
            put("p_title", note.title)
            put("p_content_markdown", note.contentMarkdown)
            put("p_excerpt", note.excerpt)
            put("p_is_pinned", note.isPinned)
            put("p_is_quick_access", note.isQuickAccess)
            put("p_has_todos", note.hasTodos)
            put("p_is_trashed", note.isTrashed)
            putNullable("p_trashed_at", note.trashedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
            put("p_is_deleted", note.isDeleted)
            putNullable("p_deleted_at", note.deletedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
            put("p_notebook_ids", buildJsonArray { notebookIds.forEach { add(JsonPrimitive(it)) } })
            put("p_is_done", note.isDone)
        }
        val obj = callRpc("push_note", payload).jsonObject
        val status = PushStatus.valueOf(obj["status"]!!.jsonPrimitive.content)
        val row = obj["server_row"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::parseNote)
        PushResult(status, row)
    }

    override suspend fun pushTag(
        tag: SyncTagRecord,
        mutationId: String,
    ): PushResult<SyncTagRecord> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_id", tag.id)
            put("p_mutation_id", mutationId)
            put("p_base_version", tag.baseVersion)
            put("p_name", tag.name)
            put("p_is_hidden_in_sidebar", tag.isHiddenInSidebar)
            put("p_is_deleted", tag.isDeleted)
            putNullable("p_deleted_at", tag.deletedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
        }
        val obj = callRpc("push_tag", payload).jsonObject
        val status = PushStatus.valueOf(obj["status"]!!.jsonPrimitive.content)
        val row = obj["server_row"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::parseTag)
        PushResult(status, row)
    }

    override suspend fun pushReminder(
        reminder: SyncReminderRecord,
        mutationId: String,
    ): PushResult<SyncReminderRecord> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_id", reminder.id)
            put("p_mutation_id", mutationId)
            put("p_base_version", reminder.baseVersion)
            putNullable("p_note_id", reminder.noteId)
            put("p_title", reminder.title)
            put("p_trigger_at", Instant.ofEpochMilli(reminder.triggerAtEpochMs).toString())
            put("p_is_completed", reminder.isCompleted)
            putNullable("p_fired_at_android", reminder.firedAtAndroidEpochMs?.let { Instant.ofEpochMilli(it).toString() })
            putNullable("p_fired_at_desktop", reminder.firedAtDesktopEpochMs?.let { Instant.ofEpochMilli(it).toString() })
            putNullable("p_snoozed_until", reminder.snoozedUntilEpochMs?.let { Instant.ofEpochMilli(it).toString() })
            put("p_is_deleted", reminder.isDeleted)
            putNullable("p_deleted_at", reminder.deletedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
        }
        val obj = callRpc("push_reminder", payload).jsonObject
        val status = PushStatus.valueOf(obj["status"]!!.jsonPrimitive.content)
        val row = obj["server_row"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::parseReminder)
        PushResult(status, row)
    }

    override suspend fun pushAttachment(
        attachment: SyncAttachmentRecord,
        mutationId: String,
    ): PushResult<SyncAttachmentRecord> = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_id", attachment.id)
            put("p_mutation_id", mutationId)
            put("p_base_version", attachment.baseVersion)
            putNullable("p_note_id", attachment.noteId)
            put("p_file_name", attachment.fileName)
            put("p_mime_type", attachment.mimeType)
            put("p_size_bytes", attachment.sizeBytes)
            put("p_sha256", attachment.sha256)
            put("p_storage_path", attachment.storagePath.orEmpty())
            put("p_is_deleted", attachment.isDeleted)
            putNullable("p_deleted_at", attachment.deletedAtEpochMs?.let { Instant.ofEpochMilli(it).toString() })
        }
        val obj = callRpc("push_attachment", payload).jsonObject
        val status = PushStatus.valueOf(obj["status"]!!.jsonPrimitive.content)
        val row = obj["server_row"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::parseAttachment)
        PushResult(status, row)
    }

    override suspend fun pullChanges(sinceSeq: Long, pageLimit: Int): PullChangesPage = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("since_seq", sinceSeq)
            put("page_limit", pageLimit)
        }
        val obj = callRpc("pull_changes", payload).jsonObject
        PullChangesPage(
            nextSeq = obj["next_seq"]?.jsonPrimitive?.longOrNull ?: sinceSeq,
            hasMore = obj["has_more"]?.jsonPrimitive?.booleanOrNull ?: false,
            notebooks = obj["notebooks"].asObjectList(::parseNotebook),
            notes = obj["notes"].asObjectList(::parseNote),
            noteNotebooks = obj["note_notebooks"].asObjectList { link ->
                SyncNoteNotebookLink(
                    noteId = link["note_id"]!!.jsonPrimitive.content,
                    notebookId = link["notebook_id"]!!.jsonPrimitive.content,
                )
            },
            tags = obj["tags"].asObjectList(::parseTag),
            reminders = obj["reminders"].asObjectList(::parseReminder),
            attachments = obj["attachments"].asObjectList(::parseAttachment),
        )
    }

    override suspend fun uploadCover(
        remotePath: String,
        bytes: ByteArray,
        contentType: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val session = sessionProvider() ?: throw IllegalStateException("Not signed in to Supabase")
        val cleanPath = remotePath.trimStart('/')
        val conn = (URL("$baseUrl/storage/v1/object/${CoverStoragePaths.BUCKET_NAME}/$cleanPath").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("apikey", supabaseAnonKey)
            setRequestProperty("Authorization", "Bearer ${session.accessToken}")
            setRequestProperty("Content-Type", contentType)
            setRequestProperty("x-upsert", "true")
        }
        try {
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            if (code in 200..299) {
                conn.inputStream?.use { it.readBytes() }
                true
            } else {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException("Supabase Storage upload HTTP $code: $err")
            }
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun downloadCover(remotePath: String): ByteArray? = withContext(Dispatchers.IO) {
        val session = sessionProvider() ?: throw IllegalStateException("Not signed in to Supabase")
        val cleanPath = remotePath.trimStart('/')
        val conn = (URL("$baseUrl/storage/v1/object/${CoverStoragePaths.BUCKET_NAME}/$cleanPath").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("apikey", supabaseAnonKey)
            setRequestProperty("Authorization", "Bearer ${session.accessToken}")
        }
        try {
            val code = conn.responseCode
            when {
                code in 200..299 -> conn.inputStream.use { it.readBytes() }
                code == 404 -> null
                else -> {
                    val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IOException("Supabase Storage download HTTP $code: $err")
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun callRpc(rpcName: String, payload: JsonObject): JsonElement {
        val session = sessionProvider() ?: throw IllegalStateException("Not signed in to Supabase")
        val raw = postJson(
            url = "$baseUrl/rest/v1/rpc/$rpcName",
            body = payload.toString(),
            bearerToken = session.accessToken,
        )
        return json.parseToJsonElement(raw)
    }

    private fun postJson(url: String, body: String, bearerToken: String?): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("apikey", supabaseAnonKey)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (bearerToken != null) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            ServerClockSync.updateFromHttpDateHeader(conn.getHeaderField("Date"))
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Supabase HTTP $code: $text")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAuthSession(raw: String, fallbackEmail: String): SupabaseSession {
        val obj = json.parseToJsonElement(raw).jsonObject
        val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull
            ?: throw IOException("Supabase auth succeeded without access_token (check email confirmation settings)")
        val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
        val userObj = obj["user"]?.jsonObject
        val userId = userObj?.get("id")?.jsonPrimitive?.contentOrNull
            ?: throw IOException("Missing user.id in Supabase auth response")
        val email = userObj["email"]?.jsonPrimitive?.contentOrNull ?: fallbackEmail
        return SupabaseSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = userId,
            email = email,
            expiresAtEpochSec = Instant.now().epochSecond + expiresIn,
        )
    }

    private fun parseNotebook(obj: JsonObject) = SyncNotebookRecord(
        id = obj["id"]!!.jsonPrimitive.content,
        userId = obj["user_id"]?.jsonPrimitive?.contentOrNull,
        parentId = obj["parent_id"]?.jsonPrimitive?.contentOrNull,
        name = obj["name"]!!.jsonPrimitive.content,
        coverColor = obj["cover_color"]?.jsonPrimitive?.contentOrNull ?: "#3654D1",
        coverImageRemotePath = obj["cover_image_remote_path"]?.jsonPrimitive?.contentOrNull,
        icon = obj["icon"]?.jsonPrimitive?.contentOrNull ?: "book",
        sortOrder = obj["sort_order"]?.jsonPrimitive?.intOrNull ?: 0,
        isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
        deletedAtEpochMs = obj["deleted_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        baseVersion = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        isPending = false,
        createdAtEpochMs = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        updatedAtEpochMs = obj["updated_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
    )


    private fun parseNote(obj: JsonObject) = SyncNoteRecord(
        id = obj["id"]!!.jsonPrimitive.content,
        userId = obj["user_id"]?.jsonPrimitive?.contentOrNull,
        title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        contentMarkdown = obj["content_markdown"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        excerpt = obj["excerpt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        isPinned = obj["is_pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
        isQuickAccess = obj["is_quick_access"]?.jsonPrimitive?.booleanOrNull ?: false,
        hasTodos = obj["has_todos"]?.jsonPrimitive?.booleanOrNull ?: false,
        isDone = obj["is_done"]?.jsonPrimitive?.booleanOrNull ?: false,
        isTrashed = obj["is_trashed"]?.jsonPrimitive?.booleanOrNull ?: false,
        trashedAtEpochMs = obj["trashed_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
        deletedAtEpochMs = obj["deleted_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        baseVersion = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        isPending = false,
        createdAtEpochMs = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        updatedAtEpochMs = obj["updated_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
    )


    private fun parseTag(obj: JsonObject) = SyncTagRecord(
        id = obj["id"]!!.jsonPrimitive.content,
        userId = obj["user_id"]?.jsonPrimitive?.contentOrNull,
        name = obj["name"]!!.jsonPrimitive.content,
        isHiddenInSidebar = obj["is_hidden_in_sidebar"]?.jsonPrimitive?.booleanOrNull ?: false,
        isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
        deletedAtEpochMs = obj["deleted_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        baseVersion = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        isPending = false,
        createdAtEpochMs = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        updatedAtEpochMs = obj["updated_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
    )


    private fun parseReminder(obj: JsonObject) = SyncReminderRecord(
        id = obj["id"]!!.jsonPrimitive.content,
        userId = obj["user_id"]?.jsonPrimitive?.contentOrNull,
        noteId = obj["note_id"]?.jsonPrimitive?.contentOrNull,
        title = obj["title"]!!.jsonPrimitive.content,
        triggerAtEpochMs = obj["trigger_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        isCompleted = obj["is_completed"]?.jsonPrimitive?.booleanOrNull ?: false,
        firedAtAndroidEpochMs = obj["fired_at_android"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        firedAtDesktopEpochMs = obj["fired_at_desktop"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        snoozedUntilEpochMs = obj["snoozed_until"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
        deletedAtEpochMs = obj["deleted_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        baseVersion = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        isPending = false,
        createdAtEpochMs = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        updatedAtEpochMs = obj["updated_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
    )

    private fun parseAttachment(obj: JsonObject) = SyncAttachmentRecord(
        id = obj["id"]!!.jsonPrimitive.content,
        userId = obj["user_id"]?.jsonPrimitive?.contentOrNull,
        noteId = obj["note_id"]?.jsonPrimitive?.contentOrNull,
        fileName = obj["file_name"]?.jsonPrimitive?.contentOrNull ?: "image.jpg",
        mimeType = obj["mime_type"]?.jsonPrimitive?.contentOrNull ?: "image/jpeg",
        sizeBytes = obj["size_bytes"]?.jsonPrimitive?.longOrNull ?: 0L,
        sha256 = obj["sha256"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        storagePath = obj["storage_path"]?.jsonPrimitive?.contentOrNull,
        uploadState = "SYNCED",
        isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
        deletedAtEpochMs = obj["deleted_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull(),
        version = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        baseVersion = obj["version"]?.jsonPrimitive?.intOrNull ?: 1,
        isPending = false,
        createdAtEpochMs = obj["created_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
        updatedAtEpochMs = obj["updated_at"]?.jsonPrimitive?.contentOrNull?.toEpochMsOrNull() ?: System.currentTimeMillis(),
    )

    private fun kotlinx.serialization.json.JsonObjectBuilder.putNullable(key: String, value: String?) {
        if (value == null) put(key, JsonNull) else put(key, value)
    }

    private fun <T> JsonElement?.asObjectList(mapper: (JsonObject) -> T): List<T> {
        val arr = this as? JsonArray ?: return emptyList()
        return arr.mapNotNull { (it as? JsonObject)?.let(mapper) }
    }

    private fun String.toEpochMsOrNull(): Long? = runCatching { Instant.parse(this).toEpochMilli() }.getOrNull()
}
