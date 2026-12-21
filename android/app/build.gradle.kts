plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appVersion = providers.gradleProperty("appVersion").get()

android {
    namespace = "com.oleg.spanishwords"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        // Не com.oleg.spanishwords: стара HTML-апка лишається поруч разом зі своїм прогресом.
        applicationId = "com.oleg.spanishwords.app"
        minSdk = 23
        targetSdk = 36
        versionName = appVersion
        // 2.3 -> 20300, 2.3.1 -> 20301
        versionCode = appVersion.split(".").map(String::toInt)
            .let { it[0] * 10000 + it[1] * 100 + it.getOrElse(2) { 0 } }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
}
