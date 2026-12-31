import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// The key of the GitHub releases: outside the repo, made once by Orest with scripts/make_signing_key.ps1.
// The same names as in scripts/signing_tools.ps1.
val releaseKeyFolder = File(System.getProperty("user.home"), "zudon-keys")
val releaseKeyFile = File(releaseKeyFolder, "zudon-release.p12")
val releasePasswordFile = File(releaseKeyFolder, "zudon-release.password.txt")
val hasReleaseKey = releaseKeyFile.isFile && releasePasswordFile.isFile

// The upload key for the Play Store, a key of its own. Doesn't exist yet: docs/PLAY_STORE.md.
val playKeystoreProps = Properties().also { props ->
    rootProject.file("play-keystore.properties").takeIf { it.exists() }
        ?.inputStream()?.use { props.load(it) }
}
val playKeyFile = (playKeystoreProps["storeFile"] as? String)?.let { file(it) }
val hasPlayKey = playKeyFile != null && playKeyFile.isFile && playKeyFile.canonicalFile != releaseKeyFile.canonicalFile

val localProps = Properties().also { props ->
    rootProject.file("local.properties").takeIf { it.exists() }
        ?.inputStream()?.use { props.load(it) }
}

android {
    namespace = "com.zudon.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.zudon.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 228
        versionName = "0.170.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // OpenCV ships native .so per ABI; drop x86/x86_64 (no real phone needs them) to keep the
        // added APK weight to arm64 + armv7 only — halves the size cost of the tracking library.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "SUPABASE_URL", "\"${localProps["supabase.url"] ?: ""}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProps["supabase.anonKey"] ?: ""}\"")
        buildConfigField("String", "SUPABASE_GOOGLE_WEB_CLIENT_ID", "\"${localProps["supabase.googleWebClientId"] ?: ""}\"")
    }

    flavorDimensions += "distribution"
    productFlavors {
        // Sideloaded builds: in-app GitHub-releases updater is active.
        create("github") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION", "\"github\"")
        }
        // Play Store builds: self-update UI is fully hidden (Play policy forbids
        // self-updating apps) — Play's own update mechanism takes over instead.
        // Same applicationId and versionCode/versionName stream as github — this is
        // the same app on two channels, not two separate installs.
        create("play") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION", "\"play\"")
        }
    }

    signingConfigs {
        if (hasReleaseKey) create("githubRelease") {
            storeFile = releaseKeyFile
            storeType = "PKCS12"
            storePassword = releasePasswordFile.readText().trim()
            keyAlias = "zudon-release"
            keyPassword = storePassword
        }
        if (hasPlayKey) create("playUpload") {
            storeFile = playKeyFile
            storePassword = playKeystoreProps["storePassword"] as? String
            keyAlias = playKeystoreProps["keyAlias"] as? String
            keyPassword = playKeystoreProps["keyPassword"] as? String
        }
    }

    // Each flavor has its own key, so the build type "release" must not have one: it would win over the flavor's.
    // Debug builds use Android's own debug key and need none of these. No key = no release build, see below.
    productFlavors.getByName("github").signingConfig = signingConfigs.findByName("githubRelease")
    productFlavors.getByName("play").signingConfig = signingConfigs.findByName("playUpload")

    buildTypes {
        // An app of its own ("ZUDON debug", app/src/debug), so it can be next to the normal one on a phone.
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // Off until R8 was tried on a phone: see proguard-rules.pro.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// A release without its key stops at once. Never unsigned, never with another key.
mapOf(
    "Github" to "No key for the release: ${releaseKeyFile.name} and ${releasePasswordFile.name} must be in $releaseKeyFolder. See docs/new_key_steps.md."
        .takeUnless { hasReleaseKey },
    "Play" to "No upload key for the Play Store: play-keystore.properties must name a key of its own. See docs/PLAY_STORE.md."
        .takeUnless { hasPlayKey }
).forEach { (flavor, missing) ->
    val check = tasks.register("check${flavor}ReleaseKey") {
        doLast { if (missing != null) throw GradleException(missing) }
    }
    tasks.matching { it.name == "pre${flavor}ReleaseBuild" }.configureEach { dependsOn(check) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.activity.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.coil.compose)

    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.functions)
    implementation(libs.ktor.client.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    implementation(libs.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.compiler.work)

    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.video)
    implementation(libs.camerax.view)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)

    // OpenCV (official Maven Central AAR) — the main `video` module ships TrackerVit, the
    // DNN single-object tracker that replaced the hand-rolled colour/blob/NCC tracking.
    implementation(libs.opencv)

    testImplementation(libs.junit)
    // Desktop OpenCV (Windows/Linux/macOS natives) so JVM unit tests can run real OpenCV calls.
    testImplementation(libs.opencv.desktop)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

// JVM unit tests run OpenCV from the desktop build above. Keep the Android AAR's Java classes off
// that runtime classpath: they're a newer version whose native-method bindings don't match the
// desktop library.
configurations.configureEach {
    if (name.endsWith("UnitTestRuntimeClasspath")) {
        exclude(group = "org.opencv", module = "opencv")
    }
}
