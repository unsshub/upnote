package com.personal.notes.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personal.notes.data.model.CompletedTodoStyle
import com.personal.notes.data.model.DefaultHeadingStyle
import com.personal.notes.data.model.FontFamilyChoice
import com.personal.notes.data.model.NoteListLayout
import com.personal.notes.data.model.SortDirection
import com.personal.notes.data.model.SortField
import com.personal.notes.data.model.ThemeMode
import com.personal.notes.data.model.UserPreferences
import com.personal.notes.sync.SupabaseSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "folio_preferences")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_HEX = stringPreferencesKey("accent_hex")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val PARAGRAPH_SPACING = floatPreferencesKey("paragraph_spacing")
        val DEFAULT_HEADING = stringPreferencesKey("default_heading")
        val COMPLETED_TODO_STYLE = stringPreferencesKey("completed_todo_style")
        val TYPEWRITER_MODE = booleanPreferencesKey("typewriter_mode")
        val LARGE_IMAGES = booleanPreferencesKey("large_images")
        val NOTE_LIST_LAYOUT = stringPreferencesKey("note_list_layout")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val SIGNED_IN_EMAIL = stringPreferencesKey("signed_in_email")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val REAL_SYNC_BOOTSTRAP_DONE = booleanPreferencesKey("real_sync_bootstrap_done")
        val LAST_CHANGE_SEQ = longPreferencesKey("last_change_seq")
        val AUTH_ACCESS_TOKEN = stringPreferencesKey("auth_access_token")
        val AUTH_REFRESH_TOKEN = stringPreferencesKey("auth_refresh_token")
        val AUTH_USER_ID = stringPreferencesKey("auth_user_id")
        val AUTH_EXPIRES_AT = longPreferencesKey("auth_expires_at")
        val SERVER_CLOCK_SKEW_MS = longPreferencesKey("server_clock_skew_ms")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            accentHex = prefs[Keys.ACCENT_HEX] ?: "#3654D1",
            fontFamily = prefs[Keys.FONT_FAMILY]?.let { runCatching { FontFamilyChoice.valueOf(it) }.getOrNull() }
                ?: FontFamilyChoice.SANS,
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 16,
            lineSpacing = prefs[Keys.LINE_SPACING] ?: 1.4f,
            paragraphSpacing = prefs[Keys.PARAGRAPH_SPACING] ?: 1.0f,
            defaultHeadingStyle = prefs[Keys.DEFAULT_HEADING]?.let {
                runCatching { DefaultHeadingStyle.valueOf(it) }.getOrNull()
            } ?: DefaultHeadingStyle.H1,
            completedTodoStyle = prefs[Keys.COMPLETED_TODO_STYLE]?.let {
                runCatching { CompletedTodoStyle.valueOf(it) }.getOrNull()
            } ?: CompletedTodoStyle.STRIKETHROUGH,
            typewriterMode = prefs[Keys.TYPEWRITER_MODE] ?: false,
            largeImages = prefs[Keys.LARGE_IMAGES] ?: false,
            noteListLayout = prefs[Keys.NOTE_LIST_LAYOUT]?.let {
                runCatching { NoteListLayout.valueOf(it) }.getOrNull()
            } ?: NoteListLayout.LIST,
            sortField = prefs[Keys.SORT_FIELD]?.let {
                runCatching { SortField.valueOf(it) }.getOrNull()
            } ?: SortField.UPDATED_AT,
            sortDirection = prefs[Keys.SORT_DIRECTION]?.let {
                runCatching { SortDirection.valueOf(it) }.getOrNull()
            } ?: SortDirection.DESC,
            signedInEmail = prefs[Keys.SIGNED_IN_EMAIL],
            lastSyncedAt = prefs[Keys.LAST_SYNCED_AT],
            realSyncBootstrapDone = prefs[Keys.REAL_SYNC_BOOTSTRAP_DONE] ?: false,
            lastChangeSeq = prefs[Keys.LAST_CHANGE_SEQ] ?: 0L,
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateAccentHex(hex: String) {
        context.dataStore.edit { it[Keys.ACCENT_HEX] = hex }
    }

    suspend fun updateFontFamily(family: FontFamilyChoice) {
        context.dataStore.edit { it[Keys.FONT_FAMILY] = family.name }
    }

    suspend fun updateFontSize(sizeSp: Int) {
        context.dataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(12, 28) }
    }

    suspend fun updateLineSpacing(spacing: Float) {
        context.dataStore.edit { it[Keys.LINE_SPACING] = spacing.coerceIn(1.0f, 2.5f) }
    }

    suspend fun updateDefaultHeading(style: DefaultHeadingStyle) {
        context.dataStore.edit { it[Keys.DEFAULT_HEADING] = style.name }
    }

    suspend fun updateCompletedTodoStyle(style: CompletedTodoStyle) {
        context.dataStore.edit { it[Keys.COMPLETED_TODO_STYLE] = style.name }
    }

    suspend fun updateTypewriterMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TYPEWRITER_MODE] = enabled }
    }

    suspend fun updateLargeImages(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LARGE_IMAGES] = enabled }
    }

    suspend fun updateListLayout(layout: NoteListLayout) {
        context.dataStore.edit { it[Keys.NOTE_LIST_LAYOUT] = layout.name }
    }

    suspend fun updateSort(field: SortField, direction: SortDirection) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_DIRECTION] = direction.name
        }
    }

    suspend fun setSignedInEmail(email: String?) {
        context.dataStore.edit {
            if (email == null) it.remove(Keys.SIGNED_IN_EMAIL)
            else it[Keys.SIGNED_IN_EMAIL] = email
        }
    }

    suspend fun setLastSyncedAt(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_AT] = timestamp }
    }

    suspend fun getRealSyncBootstrapDone(): Boolean =
        context.dataStore.data.map { it[Keys.REAL_SYNC_BOOTSTRAP_DONE] ?: false }.first()

    suspend fun setRealSyncBootstrapDone(done: Boolean) {
        context.dataStore.edit { it[Keys.REAL_SYNC_BOOTSTRAP_DONE] = done }
    }

    suspend fun getLastChangeSeq(): Long =
        context.dataStore.data.map { it[Keys.LAST_CHANGE_SEQ] ?: 0L }.first()

    suspend fun setLastChangeSeq(seq: Long) {
        context.dataStore.edit { it[Keys.LAST_CHANGE_SEQ] = seq }
    }

    suspend fun getServerClockSkewMs(): Long =
        context.dataStore.data.map { it[Keys.SERVER_CLOCK_SKEW_MS] ?: 0L }.first()

    suspend fun setServerClockSkewMs(skewMs: Long) {
        context.dataStore.edit { it[Keys.SERVER_CLOCK_SKEW_MS] = skewMs }
    }

    suspend fun getSupabaseSession(): SupabaseSession? = context.dataStore.data.map { prefs ->
        val token = prefs[Keys.AUTH_ACCESS_TOKEN] ?: return@map null
        val userId = prefs[Keys.AUTH_USER_ID] ?: return@map null
        val email = prefs[Keys.SIGNED_IN_EMAIL] ?: return@map null
        SupabaseSession(
            accessToken = token,
            refreshToken = prefs[Keys.AUTH_REFRESH_TOKEN].orEmpty(),
            userId = userId,
            email = email,
            expiresAtEpochSec = prefs[Keys.AUTH_EXPIRES_AT] ?: 0L,
        )
    }.first()

    suspend fun saveSupabaseSession(session: SupabaseSession?) {
        context.dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.AUTH_ACCESS_TOKEN)
                prefs.remove(Keys.AUTH_REFRESH_TOKEN)
                prefs.remove(Keys.AUTH_USER_ID)
                prefs.remove(Keys.AUTH_EXPIRES_AT)
                prefs.remove(Keys.SIGNED_IN_EMAIL)
            } else {
                prefs[Keys.AUTH_ACCESS_TOKEN] = session.accessToken
                prefs[Keys.AUTH_REFRESH_TOKEN] = session.refreshToken
                prefs[Keys.AUTH_USER_ID] = session.userId
                prefs[Keys.AUTH_EXPIRES_AT] = session.expiresAtEpochSec
                prefs[Keys.SIGNED_IN_EMAIL] = session.email
            }
        }
    }
}
