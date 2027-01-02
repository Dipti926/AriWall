import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

val releaseKeystorePath = System.getenv("ARIWALL_KEYSTORE_PATH")
    ?: keystoreProperties.getProperty("storeFile")
val releaseKeystoreBase64 = System.getenv("ARIWALL_KEYSTORE_BASE64")
val releaseKeystorePassword = System.getenv("ARIWALL_KEYSTORE_PASSWORD")
    ?: keystoreProperties.getProperty("storePassword")
val releaseKeyAlias = System.getenv("ARIWALL_KEY_ALIAS")
    ?: keystoreProperties.getProperty("keyAlias")
val releaseKeyPassword = System.getenv("ARIWALL_KEY_PASSWORD")
    ?: keystoreProperties.getProperty("keyPassword")

val resolvedKeystoreFile = when {
    !releaseKeystorePath.isNullOrBlank() -> {
        val candidate = file(releaseKeystorePath)
        if (candidate.isAbsolute) candidate else rootProject.file(releaseKeystorePath)
    }
    !releaseKeystoreBase64.isNullOrBlank() -> {
        val decodedFile = layout.buildDirectory.file("tmp/signing/ariwall-release.jks").get().asFile
        decodedFile.parentFile.mkdirs()
        decodedFile.writeBytes(Base64.getDecoder().decode(releaseKeystoreBase64.trim()))
        decodedFile
    }
    else -> null
}

val hasReleaseSigning = resolvedKeystoreFile != null &&
    resolvedKeystoreFile.exists() &&
    !releaseKeystorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

val requireReleaseSigning =
    System.getenv("ARIWALL_REQUIRE_RELEASE_SIGNING")?.equals("true", ignoreCase = true) == true ||
        System.getenv("CI")?.equals("true", ignoreCase = true) == true

val buildingReleaseTask = gradle.startParameter.taskNames.any { task ->
    task.contains("Release", ignoreCase = true)
}

if (requireReleaseSigning && buildingReleaseTask && !hasReleaseSigning) {
    throw GradleException(
        "Common release keystore is required for CI/release builds but missing. " +
            "Set ARIWALL_KEYSTORE_PATH (or ARIWALL_KEYSTORE_BASE64), ARIWALL_KEYSTORE_PASSWORD, " +
            "ARIWALL_KEY_ALIAS, and ARIWALL_KEY_PASSWORD."
    )
}

android {
    namespace = "com.dipti.ariwall"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dipti.ariwall"
        minSdk = 29
        targetSdk = 35
        versionCode = 8
        versionName = "2.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedKeystoreFile
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                // Local non-CI fallback so developers without the private keystore can still build.
                signingConfigs.getByName("debug")
            }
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.paging.runtime.ktx)
    implementation(libs.androidx.paging.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.haze)

    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.org.json)
}
