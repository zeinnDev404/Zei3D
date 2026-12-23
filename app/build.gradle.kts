import groovy.json.JsonSlurper
import java.net.URL
import java.util.concurrent.Executors

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.zei3d.app"
    compileSdk = 36

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "com.zei3d.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "0.2.9"

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++20"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }

    externalNativeBuild {
        cmake {
            path = file("../native/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

// Import Blender's official SVG UI icon library into APK assets.
// The source is pinned to Blender's main branch at build time.
val blenderIconAssets = file("src/main/assets/blender_icons_svg")
val importBlenderIcons = tasks.register("importBlenderIcons") {
    outputs.dir(blenderIconAssets)
    outputs.upToDateWhen {
        (blenderIconAssets.listFiles()?.count { it.isFile && it.extension == "svg" } ?: 0) >= 700
    }
    doLast {
        blenderIconAssets.mkdirs()
        val apiUrl = URL("https://api.github.com/repos/blender/blender/contents/release/datafiles/icons_svg?ref=main")
        val listing = apiUrl.openConnection().apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Zei3D-Blender-Icon-Importer")
            connectTimeout = 20000
            readTimeout = 60000
        }.getInputStream().bufferedReader().use { it.readText() }
        val entries = (JsonSlurper().parseText(listing) as List<*>)
            .filterIsInstance<Map<*, *>>()
            .filter { it["type"] == "file" && (it["name"] as? String)?.endsWith(".svg") == true }

        check(entries.size >= 700) { "Blender icon source returned only ${entries.size} SVG files; refusing an incomplete import." }

        val pool = Executors.newFixedThreadPool(8)
        try {
            val downloads = entries.map { entry ->
                pool.submit {
                    val name = entry["name"] as String
                    val target = File(blenderIconAssets, name)
                    if (!target.exists() || target.length() == 0L) {
                        val source = URL(entry["download_url"] as String).openConnection().apply {
                            setRequestProperty("User-Agent", "Zei3D-Blender-Icon-Importer")
                            connectTimeout = 20000
                            readTimeout = 60000
                        }
                        source.getInputStream().use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        check(target.length() > 0L) { "Downloaded Blender icon is empty: $name" }
                    }
                }
            }
            downloads.forEach { it.get() }
        } finally {
            pool.shutdown()
        }

        File(blenderIconAssets, "SOURCE.txt").writeText(
            "Blender official UI SVG icons\n" +
            "Source: https://github.com/blender/blender/tree/main/release/datafiles/icons_svg\n" +
            "Imported files: ${entries.size}\n" +
            "License: GNU GPL-2.0-or-later; see the Blender repository COPYING file.\n"
        )
        logger.lifecycle("Imported ${entries.size} Blender UI SVG icons into ${blenderIconAssets.relativeTo(projectDir)}")
    }
}

tasks.named("preBuild").configure {
    dependsOn(importBlenderIcons)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("com.caverock:androidsvg-aar:1.4")
}
