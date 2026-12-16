plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.akshay.netmodetoggle"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.akshay.netmodetoggle"
        minSdk = 31 // setAllowedNetworkTypesForReason exists from Android 12
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }

    // A fixed signing key lets new versions install over old ones. CI passes it in through
    // the SIGNING_* environment variables (from GitHub secrets); without them the build falls
    // back to this machine's debug key.
    val keystore = System.getenv("SIGNING_KEYSTORE")
    signingConfigs {
        if (keystore != null) {
            create("fixed") {
                storeFile = file(keystore)
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("fixed") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val shizuku = "13.1.5"
    implementation("dev.rikka.shizuku:api:$shizuku")
    implementation("dev.rikka.shizuku:provider:$shizuku")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
}
