import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.otamatab"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.otamatab"
        minSdk = 26
        targetSdk = 37
        versionCode = 11
        versionName = "0.2.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    // The tests check the Spanish texts, whatever the language of the computer.
    testOptions { unitTests.all { it.systemProperty("user.language", "es") } }

    // The key that signs every release lives outside the repo; keystore.properties (gitignored) says where.
    // Phones only accept an update signed with the same key, so that file and its keystore must be backed up.
    val keys = rootProject.file("keystore.properties").takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
    if (keys != null) signingConfigs.create("release") {
        storeFile = file(keys.getProperty("storeFile"))
        storePassword = keys.getProperty("storePassword")
        keyAlias = keys.getProperty("keyAlias")
        keyPassword = keys.getProperty("keyPassword")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Without keystore.properties the APK comes out unsigned: never silently signed with another machine's key,
            // which phones would refuse as an update.
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
}
