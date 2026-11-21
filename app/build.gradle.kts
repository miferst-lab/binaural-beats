import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing: reads keystore.properties (git-ignored, repo root) or env vars
// BINAURAL_KEYSTORE_FILE / BINAURAL_KEYSTORE_PASSWORD / BINAURAL_KEY_ALIAS / BINAURAL_KEY_PASSWORD.
// Without either, release builds are left unsigned so debug/CI builds still work.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(propKey: String, envKey: String): String? =
    (keystoreProps.getProperty(propKey) ?: System.getenv(envKey))?.takeIf { it.isNotBlank() }
val releaseStoreFile = signingValue("storeFile", "BINAURAL_KEYSTORE_FILE")

// In-app trial length (days from first install). Production default is 7.
// Closed-test build: ./gradlew bundleRelease -Pbinaural.trialDays=30
// Any non-default value adds "-test" to versionName so such a build is easy to spot.
val defaultTrialDays = 7
val trialDays: Int = (project.findProperty("binaural.trialDays") as String?)
    ?.trim()?.toIntOrNull()?.also { require(it in 1..365) { "binaural.trialDays must be 1..365" } }
    ?: defaultTrialDays

android {
    namespace = "com.miferstlab.binauralbeats"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.miferstlab.binauralbeats"
        minSdk = 26
        targetSdk = 36
        versionCode = 18
        versionName = "1.8.1"
        if (trialDays != defaultTrialDays) versionNameSuffix = "-test"

        buildConfigField("int", "TRIAL_DAYS", trialDays.toString())

        // Ship only the translated languages (drops stray library locales); keep in sync with
        // res/xml/locales_config.xml.
        resourceConfigurations += listOf("en", "pl", "de", "es", "fr", "it", "pt", "uk")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    bundle {
        // All app languages stay in the base APK so the Android 13+ per-app language picker
        // can switch instantly, without Play having to download a language split.
        language { enableSplit = false }
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = signingValue("storePassword", "BINAURAL_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "BINAURAL_KEY_ALIAS") ?: "binaural-upload"
                keyPassword = signingValue("keyPassword", "BINAURAL_KEY_PASSWORD")
                    ?: signingValue("storePassword", "BINAURAL_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.android.billing)
    // Billing pulls an ancient androidx.fragment:1.1.0 transitively; ActivityResult APIs need >= 1.3.
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    testImplementation(libs.junit)
}
