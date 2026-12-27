plugins {
    id("com.android.application")
}

android {
    namespace = "com.example.mmmfingers"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.mmmfingers"
        minSdk = 23
        targetSdk = 35
        versionCode = 2
        versionName = "2.0-java"
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
}
