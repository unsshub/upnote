package com.personal.notes.desktop.data

import com.personal.notes.desktop.DesktopBuildConfig
import com.personal.notes.sync.SupabaseSession
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

@Serializable
data class DesktopConfigState(
    val session: SupabaseSession? = null,
    val darkMode: Boolean = false,
    val largeImages: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
)

data class SupabaseEndpointConfig(
    val url: String,
    val anonKey: String,
) {
    val isConfigured: Boolean get() = url.isNotBlank() && anonKey.isNotBlank()
}

class DesktopSessionStore(
    private val configFile: File = defaultConfigFile(),
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    @Synchronized
    fun load(): DesktopConfigState {
        if (!configFile.exists()) return DesktopConfigState()
        return runCatching {
            json.decodeFromString<DesktopConfigState>(configFile.readText())
        }.getOrElse { DesktopConfigState() }
    }

    @Synchronized
    fun save(state: DesktopConfigState) {
        configFile.parentFile?.mkdirs()
        configFile.writeText(json.encodeToString(state))
        runCatching {
            Files.setPosixFilePermissions(
                configFile.toPath(),
                PosixFilePermissions.fromString("rw-------"),
            )
        }
    }

    fun getSession(): SupabaseSession? = load().session

    fun saveSession(session: SupabaseSession?) {
        val current = load()
        save(current.copy(session = session))
    }

    fun setDarkMode(dark: Boolean) {
        val current = load()
        save(current.copy(darkMode = dark))
    }

    fun setLargeImages(enabled: Boolean) {
        val current = load()
        save(current.copy(largeImages = enabled))
    }

    fun setLastSyncedAt(epochMs: Long) {
        val current = load()
        save(current.copy(lastSyncedAtEpochMs = epochMs))
    }

    companion object {
        fun defaultDataDir(): File {
            val xdgData = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                ?: File(System.getProperty("user.home"), ".local/share").absolutePath
            return File(xdgData, "folio-notes").apply { mkdirs() }
        }

        fun defaultConfigDir(): File {
            val xdgConfig = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
                ?: File(System.getProperty("user.home"), ".config").absolutePath
            return File(xdgConfig, "folio-notes").apply { mkdirs() }
        }

        fun defaultDbFile(): File = File(defaultDataDir(), "folio_notes.db")

        fun defaultConfigFile(): File = File(defaultConfigDir(), "session.json")

        fun resolveSupabaseConfig(): SupabaseEndpointConfig {
            val envUrl = System.getenv("SUPABASE_URL").orEmpty().trim()
            val envKey = System.getenv("SUPABASE_ANON_KEY").orEmpty().trim()
            if (envUrl.isNotBlank() && envKey.isNotBlank()) {
                return SupabaseEndpointConfig(envUrl, envKey)
            }
            // Fallback to local.properties in working dir or parent dir during local runs
            for (candidate in listOf(File("local.properties"), File("../local.properties"))) {
                if (candidate.exists()) {
                    val props = Properties().apply { candidate.inputStream().use { load(it) } }
                    val u = props.getProperty("SUPABASE_URL", "").trim()
                    val k = props.getProperty("SUPABASE_ANON_KEY", "").trim()
                    if (u.isNotBlank() && k.isNotBlank()) {
                        return SupabaseEndpointConfig(u, k)
                    }
                }
            }
            return SupabaseEndpointConfig(
                url = DesktopBuildConfig.SUPABASE_URL.trim(),
                anonKey = DesktopBuildConfig.SUPABASE_ANON_KEY.trim(),
            )
        }
    }
}
