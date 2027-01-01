plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.voswinck.gazemaze"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.voswinck.gazemaze"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "1.2.3"
    }

    signingConfigs {
        create("release") {
            val keystorePath = providers.environmentVariable("GAZEMAZE_KEYSTORE").orNull
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable(
                    "GAZEMAZE_KEYSTORE_PASSWORD"
                ).orNull
                keyAlias = providers.environmentVariable("GAZEMAZE_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("GAZEMAZE_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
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
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    val cameraX = "1.4.2"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("com.google.mediapipe:tasks-vision:0.10.35")

    testImplementation("junit:junit:4.13.2")
}

tasks.register("verifyReleaseConfiguration") {
    doLast {
        if (providers.environmentVariable("GAZEMAZE_KEYSTORE").orNull.isNullOrBlank()) {
            throw GradleException("Set GAZEMAZE_KEYSTORE to release a signed build.")
        }
    }
}

tasks.matching { it.name == "bundleRelease" }.configureEach {
    dependsOn("verifyReleaseConfiguration")
}
