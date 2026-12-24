plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val blenderRuntimeStage = rootProject.projectDir.resolve("third_party/blender_build_android/android_apk_stage_full")
val blenderRuntimeAvailable = blenderRuntimeStage.resolve("lib/arm64-v8a/libblender.so").isFile &&
    blenderRuntimeStage.resolve("lib/arm64-v8a/libSDL3.so").isFile &&
    blenderRuntimeStage.resolve("assets/extract").isDirectory

val generateZei3DBrandAssets by tasks.registering(Exec::class) {
    group = "build setup"
    description = "Generate Zei3D launcher and home background PNG assets."
    workingDir = rootProject.projectDir
    commandLine("python3", "tools/generate_brand_assets.py")
}

val syncBlenderIcons by tasks.registering(Exec::class) {
    group = "build setup"
    description = "Download Blender's original SVG UI icon library when needed."
    workingDir = rootProject.projectDir
    commandLine("python3", "tools/sync_blender_icons.py")
}

val validateBlenderIcons by tasks.registering(Exec::class) {
    group = "verification"
    description = "Verify original Blender SVG assets and every statically referenced UI icon."
    workingDir = rootProject.projectDir
    commandLine("python3", "tools/validate_blender_icons.py")
    dependsOn(syncBlenderIcons)
}

tasks.named("preBuild").configure {
    dependsOn(validateBlenderIcons, generateZei3DBrandAssets)
}

android {
    namespace = "com.zei3d.app"
    compileSdk = 36

    ndkVersion = "28.2.13676358"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    defaultConfig {
        applicationId = "com.zei3d.app"
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 49
        versionName = "0.5.11"
        buildConfigField("boolean", "BLENDER_RUNTIME_AVAILABLE", blenderRuntimeAvailable.toString())
        externalNativeBuild {
            cmake { cppFlags += "-std=c++20" }
        }
    }

    buildTypes { release { isMinifyEnabled = false } }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            java.srcDir("../third_party/blender/release/android/app/src/main/java")
            jniLibs.srcDir(blenderRuntimeStage.resolve("lib"))
            assets.srcDir(blenderRuntimeStage.resolve("assets"))
        }
    }

    externalNativeBuild {
        cmake {
            path = file("../native/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
