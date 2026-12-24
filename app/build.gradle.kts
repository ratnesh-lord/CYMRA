plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.dagger.hilt.android)
}

// Auto-enable native C++ DSP build when CMake is available in Android SDK (or forced via -PenableNativeDsp=true).
// This guarantees GitHub Actions builds libfable_dsp.so for arm64-v8a (Nothing Phone 2a),
// while local environments without CMake still compile cleanly using the mirrored Kotlin DSP engine.
val localSdkDir = System.getenv("ANDROID_HOME")
    ?: System.getenv("ANDROID_SDK_ROOT")
    ?: "${System.getProperty("user.home")}/AppData/Local/Android/Sdk"
val cmakeInstalledInSdk = file("$localSdkDir/cmake").let { it.exists() && (it.listFiles()?.isNotEmpty() == true) }
val enableNativeDsp: Boolean = (project.findProperty("enableNativeDsp") as String?)?.toBoolean()
    ?: cmakeInstalledInSdk

android {
    namespace = "com.fable.audio"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cymra.audio"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("boolean", "NATIVE_DSP_COMPILED", enableNativeDsp.toString())

        if (enableNativeDsp) {
            ndk {
                // arm64-v8a is the native architecture for Nothing Phone (2a) (Dimensity 7200 Pro)
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
            }
            externalNativeBuild {
                cmake {
                    cppFlags += listOf("-std=c++17", "-O3", "-ffast-math", "-Wall", "-Wextra")
                    arguments += listOf("-DANDROID_STL=c++_shared")
                }
            }
        }
    }

    signingConfigs {
        val keystorePath = System.getenv("CYMRA_KEYSTORE_PATH")
        val keystorePass = System.getenv("CYMRA_KEYSTORE_PASSWORD")
        val keyAliasName = System.getenv("CYMRA_KEY_ALIAS")
        val keyPass = System.getenv("CYMRA_KEY_PASSWORD")
        if (!keystorePath.isNullOrBlank() &&
            !keystorePass.isNullOrBlank() &&
            !keyAliasName.isNullOrBlank() &&
            !keyPass.isNullOrBlank() &&
            file(keystorePath).exists()
        ) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePass
                keyAlias = keyAliasName
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    if (enableNativeDsp) {
        externalNativeBuild {
            cmake {
                path = file("../native/dsp_core/CMakeLists.txt")
                version = "3.22.1"
            }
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.common)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
