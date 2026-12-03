plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.symphonysimper.launcher.baselineprofile"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    testOptions.managedDevices.localDevices.create("pixel6Api36") {
        device = "Pixel 6"
        sdkVersion = 36
        systemImageSource = "google_apis_playstore"
        testedAbi = "x86_64"
    }

    buildTypes {
        create("dev")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Below API 34, Macrobenchmark resets the app by reinstalling it, which wipes its data.
// So the profile records on an API 36 emulator, never on a connected phone.
baselineProfile {
    managedDevices += "pixel6Api36"
    useConnectedDevices = false
}

androidComponents {
    onVariants { variant ->
        val suffix = if (variant.name.endsWith("Dev")) ".dev" else ""
        variant.instrumentationRunnerArguments.put("targetAppId", "com.symphonysimper.launcher$suffix")
    }
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
