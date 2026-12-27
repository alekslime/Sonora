plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.sonora"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.spindle.player"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Only the languages Spindle is translated into; libraries'
        // other translations would make the app claim languages it lacks.
        resourceConfigurations += listOf("en", "de", "es", "sq")
    }

    // Release key from ~/.gradle/gradle.properties (sonora.storeFile and
    // friends), never from the repo. Machines without it fall back to the
    // debug key so assembleRelease still works for anyone who clones this.
    val releaseStore = (findProperty("sonora.storeFile") as String?)?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = releaseStore
                storePassword = findProperty("sonora.storePassword") as String
                keyAlias = findProperty("sonora.keyAlias") as String
                keyPassword = findProperty("sonora.keyPassword") as String
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinks and optimises Compose heavily: release builds
            // are much smoother than debug, which runs Compose unoptimised.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    // Applies the baseline profiles bundled in Compose/Media3 at install
    // time, so sideloaded builds start and scroll AOT-compiled.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.haze)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.material3)
    implementation(libs.compose.runtime)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.common)
    implementation(libs.media3.session)
    implementation(libs.datastore.preferences)
    testImplementation(libs.junit)
    // Real org.json for JVM tests (the android.jar copy is a stub there).
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit.ext)
    // Older Espresso reflects on InputManager.getInstance, which newer Android removed.
    androidTestImplementation(libs.androidx.test.espresso)
}
