plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.smartcard"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.smartcard"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures { buildConfig = true }
    flavorDimensions += "mode"
    productFlavors {
        create("live") {
            dimension = "mode"
            buildConfigField("boolean", "PREVIEW_MODE", "false")
            manifestPlaceholders["applicationLabel"] = "@string/app_name"
        }
        create("preview") {
            dimension = "mode"
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            buildConfigField("boolean", "PREVIEW_MODE", "true")
            manifestPlaceholders["applicationLabel"] = "ReleasePass Preview"
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "BACKEND_BASE_URL", "\"http://10.0.2.2:8000\"")
        }
        release {
            buildConfigField("String", "BACKEND_BASE_URL", "\"https://releasepass.invalid\"")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

androidComponents {
    beforeVariants(selector().withFlavor("mode" to "preview").withBuildType("release")) { it.enable = false }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
