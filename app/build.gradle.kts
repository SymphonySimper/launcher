import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.androidx.baselineprofile)
}

fun git(vararg args: String): String? = runCatching {
    providers.exec { commandLine("git", *args) }.standardOutput.asText.get().trim()
}.getOrNull()

val commitCount: Int = git("rev-list", "--count", "HEAD")?.toInt()?.also {
    check(git("rev-parse", "--is-shallow-repository") != "true") {
        "The version code is the commit count, which a shallow clone gets wrong. Run git fetch --unshallow."
    }
} ?: 1

val commitDate: String = git("log", "-1", "--format=%ct")?.let {
    Instant.ofEpochSecond(it.toLong()).atZone(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy.MM.dd"))
} ?: "0000.00.00"

android {
    namespace = "com.symphonysimper.launcher"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.symphonysimper.launcher"
        minSdk = 33
        targetSdk = 37
        versionCode = commitCount
        versionName = "$commitDate.$commitCount"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions.managedDevices.localDevices.create("pixel6Api36") {
        device = "Pixel 6"
        sdkVersion = 36
        systemImageSource = "google_apis_playstore"
        testedAbi = "x86_64"
    }

    signingConfigs {
        fun signing(name: String) = providers.environmentVariable(name).orElse(providers.gradleProperty(name))
        val keystore = signing("SIGNING_KEYSTORE").orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = signing("SIGNING_STORE_PASSWORD").get()
                keyAlias = signing("SIGNING_KEY_ALIAS").get()
                keyPassword = signing("SIGNING_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            optimization {
                enable = true
            }
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        create("dev") {
            initWith(getByName("release"))
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    lint {
        warningsAsErrors = true
    }
    sourceSets {
        getByName("dev").baselineProfiles.directories += "src/release/generated/baselineProfiles"
        getByName("androidTest").assets.directories += "build/store"
    }
}

androidComponents {
    // The baseline profile plugin copies each build type into a nonMinified one to record the profile from.
    // Those copies must keep real class names. Otherwise the profile won't match anything in the release
    // build. This runs after the plugin has made them.
    finalizeDsl { android ->
        android.buildTypes.filter { it.name.startsWith("nonMinified") }.forEach { it.optimization.enable = false }
    }
}

baselineProfile {
    dexLayoutOptimization = true
}

kotlin {
    compilerOptions {
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
    lintChecks(project(":lint"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.uiautomator)
    androidTestUtil(files(providers.environmentVariable("STORE_APPS").map { File(it).listFiles()!!.toList() }))
}
