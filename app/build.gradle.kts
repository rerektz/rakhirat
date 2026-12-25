plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.rakhirat"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.rakhirat"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "1.5.4"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Signing release dari env (RA_KEYSTORE/RA_STORE_PASSWORD/RA_KEY_ALIAS/RA_KEY_PASSWORD); kosong = unsigned, file kunci tak pernah masuk repo.
    signingConfigs {
        val ks = System.getenv("RA_KEYSTORE")?.takeIf { it.isNotBlank() }
        if (ks != null) create("release") {
            storeFile = file(ks)
            storePassword = System.getenv("RA_STORE_PASSWORD")
            keyAlias = System.getenv("RA_KEY_ALIAS")
            keyPassword = System.getenv("RA_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            if (System.getenv("RA_KEYSTORE").isNullOrBlank().not())
                signingConfig = signingConfigs.getByName("release")
        }
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies { testImplementation("junit:junit:4.13.2") }
