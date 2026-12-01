import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("com.jaswanth.panda.windows.WindowsMainKt")
}

dependencies {
    implementation(project(":core"))
    // Pure local JSON parser (zero network behavior)
    implementation("org.json:json:20231013")

    testImplementation(libs.junit)
}
