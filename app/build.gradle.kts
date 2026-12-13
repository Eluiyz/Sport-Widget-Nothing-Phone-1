plugins {
    id("com.android.application")
}

android {
    namespace = "com.eluiyz.sportwidget"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.eluiyz.sportwidget"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
