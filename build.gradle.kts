buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.json:json:20231013")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
}
