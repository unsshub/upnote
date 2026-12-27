import org.jetbrains.compose.desktop.application.dsl.TargetFormat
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
