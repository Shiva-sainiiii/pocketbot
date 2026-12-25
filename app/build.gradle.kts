plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "dev.bot"
    compileSdk = 35
    defaultConfig { applicationId = "dev.bot"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0" }
    signingConfigs { getByName("debug") {
        storeFile = rootProject.file("sign.p12"); storePassword = "android"
        keyAlias = "androiddebugkey"; keyPassword = "android"
    } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
