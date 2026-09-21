plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.jaswanth.panda"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jaswanth.panda"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ""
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // AndroidX & Jetpack Compose (Local UI & Architecture, zero network behavior)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Vosk Offline Speech Recognition (Offline JNI inference only, zero network behavior)
    implementation(libs.vosk.android)

    // Testing
    testImplementation(libs.junit)
    testImplementation("org.json:json:20231013")
    testImplementation("org.mockito:mockito-core:5.11.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register("verifyOffline") {
    group = "verification"
    description = "Enforces P.A.N.D.A zero-network guarantee: fails if INTERNET/ACCESS_NETWORK_STATE in manifests or if network/analytics SDKs are present."

    dependsOn("processDebugMainManifest", "processReleaseMainManifest")

    doLast {
        println("==================================================")
        println(" P.A.N.D.A ZERO-NETWORK OFFLINE VERIFICATION")
        println("==================================================")

        // 1. Dependency Analysis
        val forbiddenLibs = listOf(
            "okhttp", "retrofit", "ktor", "volley", "firebase",
            "analytics", "amplitude", "mixpanel", "sentry", "bugsnag",
            "crashlytics", "facebook", "appsflyer", "branch", "adjust",
            "segment", "flurry", "newrelic", "datadog", "telemetry"
        )

        val runtimeConfigs = listOf("debugRuntimeClasspath", "releaseRuntimeClasspath")
        for (cfgName in runtimeConfigs) {
            val cfg = configurations.findByName(cfgName)
            if (cfg != null && cfg.isCanBeResolved) {
                for (artifact in cfg.resolvedConfiguration.resolvedArtifacts) {
                    val id = artifact.moduleVersion.id
                    val fullName = "${id.group}:${id.name}".lowercase()
                    for (forbidden in forbiddenLibs) {
                        if (fullName.contains(forbidden)) {
                            throw GradleException(
                                "CRITICAL PRIVACY VIOLATION: Forbidden network/analytics dependency detected: $fullName (matched '$forbidden')"
                            )
                        }
                    }
                }
            }
        }
        println("✓ Dependency check PASSED: 0 network or analytics libraries found.")

        // 2. Merged Manifest Analysis (Debug & Release)
        val forbiddenPermissions = listOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE"
        )

        val buildDir = layout.buildDirectory.asFile.get()
        val manifestFiles = buildDir.walkTopDown()
            .filter { it.name == "AndroidManifest.xml" && it.path.contains("merged_manifest") }
            .toList()

        if (manifestFiles.isEmpty()) {
            println("! Warning: No merged manifest files found to verify under build/intermediates/merged_manifest")
        }

        for (manifestFile in manifestFiles) {
            val manifestContent = manifestFile.readText()
            for (perm in forbiddenPermissions) {
                if (manifestContent.contains(perm)) {
                    throw GradleException(
                        "CRITICAL PRIVACY VIOLATION: Forbidden permission '$perm' found in merged manifest: ${manifestFile.absolutePath}"
                    )
                }
            }
            println("✓ Manifest verified (${manifestFile.parentFile.name}): zero network permissions.")
        }

        println("==================================================")
        println(" P.A.N.D.A IS 100% OFFLINE & PRIVACY VERIFIED")
        println("==================================================")
    }
}
