plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "cu.cubapay"
    compileSdk = 35
    defaultConfig { applicationId = "cu.cubapay"; minSdk = 23; targetSdk = 35; versionCode = 1; versionName = "1.0.0" }
    buildTypes {
        debug { versionNameSuffix = "-debug" }
        release { isMinifyEnabled = false; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":cubapay-sdk"))
    implementation("androidx.core:core-ktx:1.15.0")
}
