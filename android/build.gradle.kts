buildscript {
    dependencies {
        // Kotlin для вбудованої в AGP 9 підтримки; версія однакова з плагіном Compose.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
