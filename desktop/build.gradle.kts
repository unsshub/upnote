import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Properties

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(17)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val supabaseUrl: String = localProps.getProperty("SUPABASE_URL", "")
val supabaseAnonKey: String = localProps.getProperty("SUPABASE_ANON_KEY", "")

val generatedConfigDir = layout.buildDirectory.dir("generated/desktopConfig")

val generateDesktopBuildConfig by tasks.registering {
    val outDir = generatedConfigDir.get().asFile
    outputs.dir(outDir)
    inputs.property("supabaseUrl", supabaseUrl)
    inputs.property("supabaseAnonKey", supabaseAnonKey)
    doLast {
        val pkgDir = outDir.resolve("com/personal/notes/desktop")
        pkgDir.mkdirs()
        val escapedUrl = supabaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        val escapedKey = supabaseAnonKey.replace("\\", "\\\\").replace("\"", "\\\"")
        pkgDir.resolve("DesktopBuildConfig.kt").writeText(
            """
            package com.personal.notes.desktop

            object DesktopBuildConfig {
                const val SUPABASE_URL: String = "$escapedUrl"
                const val SUPABASE_ANON_KEY: String = "$escapedKey"
            }
            """.trimIndent() + "\n"
        )
    }
}

sourceSets.named("main") {
    kotlin.srcDir(generatedConfigDir)
}

tasks.named("compileKotlin") {
    dependsOn(generateDesktopBuildConfig)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

compose.desktop {
    application {
        mainClass = "com.personal.notes.desktop.MainKt"
        nativeDistributions {
            modules("java.instrument", "java.sql", "jdk.unsupported", "jdk.crypto.ec")
            targetFormats(TargetFormat.Deb)
            packageName = "folio-notes"
            packageVersion = "1.0.0"
            description = "Folio Notes — Offline-first Markdown notes synced with Supabase"
            vendor = "Personal"
            linux {
                shortcut = true
                menuGroup = "Office"
                iconFile.set(project.file("src/main/resources/folio-notes-icon.png"))
            }
        }
    }
}

val injectSystemdServiceIntoDeb by tasks.registering {
    val debDir = layout.buildDirectory.dir("compose/binaries/main/deb")
    doLast {
        val debFile = debDir.get().asFile.listFiles()?.firstOrNull { it.extension == "deb" }
            ?: error("No .deb found in ${debDir.get().asFile}")
        val workDir = layout.buildDirectory.dir("tmp/deb-systemd").get().asFile
        if (workDir.exists()) workDir.deleteRecursively()
        workDir.mkdirs()

        exec {
            commandLine("dpkg-deb", "-R", debFile.absolutePath, workDir.absolutePath)
        }

        // Install systemd --user unit + WantedBy=default.target auto-start symlink
        val systemdUserDir = workDir.resolve("usr/lib/systemd/user").apply { mkdirs() }
        val wantsDir = systemdUserDir.resolve("default.target.wants").apply { mkdirs() }
        val unitFile = systemdUserDir.resolve("folio-notes-daemon.service")
        unitFile.writeText(
            """
            [Unit]
            Description=Folio Notes Background Sync & Reminder Daemon
            After=graphical-session.target network-online.target
            Wants=network-online.target

            [Service]
            Type=simple
            ExecStart=/opt/folio-notes/bin/folio-notes --daemon
            Restart=on-failure
            RestartSec=5

            [Install]
            WantedBy=default.target
            """.trimIndent() + "\n"
        )
        val symlinkPath = wantsDir.resolve("folio-notes-daemon.service").toPath()
        Files.deleteIfExists(symlinkPath)
        Files.createSymbolicLink(symlinkPath, Paths.get("../folio-notes-daemon.service"))

        // Update postinst to reload & restart user daemon for installing user if graphical session is active
        val postinst = workDir.resolve("DEBIAN/postinst")
        if (postinst.exists()) {
            val hook = """
                # Start/restart Folio Notes background reminder daemon for the active user session
                if [ -n "${'$'}SUDO_USER" ] && [ "${'$'}SUDO_USER" != "root" ]; then
                    USER_UID=${'$'}(id -u "${'$'}SUDO_USER" 2>/dev/null || true)
                    if [ -n "${'$'}USER_UID" ] && [ -S "/run/user/${'$'}USER_UID/bus" ]; then
                        su - "${'$'}SUDO_USER" -c "XDG_RUNTIME_DIR=/run/user/${'$'}USER_UID DBUS_SESSION_BUS_ADDRESS=unix:path=/run/user/${'$'}USER_UID/bus systemctl --user daemon-reload && XDG_RUNTIME_DIR=/run/user/${'$'}USER_UID DBUS_SESSION_BUS_ADDRESS=unix:path=/run/user/${'$'}USER_UID/bus systemctl --user restart folio-notes-daemon.service" || true
                    fi
                fi
            """.trimIndent() + "\n"
            val current = postinst.readText()
            if ("folio-notes-daemon.service" !in current) {
                postinst.writeText(current.replace("exit 0", "$hook\nexit 0"))
            }
        }

        // Update prerm to stop daemon on package removal
        val prerm = workDir.resolve("DEBIAN/prerm")
        if (prerm.exists()) {
            val hook = """
                if [ -n "${'$'}SUDO_USER" ] && [ "${'$'}SUDO_USER" != "root" ]; then
                    USER_UID=${'$'}(id -u "${'$'}SUDO_USER" 2>/dev/null || true)
                    if [ -n "${'$'}USER_UID" ] && [ -S "/run/user/${'$'}USER_UID/bus" ]; then
                        su - "${'$'}SUDO_USER" -c "XDG_RUNTIME_DIR=/run/user/${'$'}USER_UID DBUS_SESSION_BUS_ADDRESS=unix:path=/run/user/${'$'}USER_UID/bus systemctl --user stop folio-notes-daemon.service" || true
                    fi
                fi
            """.trimIndent() + "\n"
            val current = prerm.readText()
            if ("folio-notes-daemon.service" !in current) {
                prerm.writeText(current.replace("exit 0", "$hook\nexit 0"))
            }
        }

        exec {
            commandLine("dpkg-deb", "-b", workDir.absolutePath, debFile.absolutePath)
        }
    }
}

tasks.matching { it.name == "packageDeb" }.configureEach {
    finalizedBy(injectSystemdServiceIntoDeb)
}
