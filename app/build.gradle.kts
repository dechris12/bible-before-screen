plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val vCode = (project.findProperty("vCode") as String?)?.toInt() ?: 1
android {
    namespace = "com.biblebeforescreen.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.havenovax.biblebeforescreen"; minSdk = 26; targetSdk = 36
        versionCode = vCode; versionName = "1.0.$vCode"
        buildConfigField("String", "GH_REPO", "\"${project.findProperty("ghRepo") ?: ""}\"")
    }
    flavorDimensions += "store"
    productFlavors {
        create("direct") { dimension = "store"; buildConfigField("boolean", "DIRECT", "true") }   // GitHub / Uptodown build, has in-app updater
        create("play") { dimension = "store"; buildConfigField("boolean", "DIRECT", "false") }    // Google Play build (AAB), no self-updater
    }
    signingConfigs {
        create("rel") {
            val f = file("release.jks")
            if (f.exists()) { storeFile = f; storePassword = System.getenv("KS_PASS"); keyAlias = "bbs"; keyPassword = System.getenv("KS_PASS") }
        }
    }
    buildTypes { release {
        signingConfig = if (file("release.jks").exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug")
        isMinifyEnabled = false } }
    buildFeatures { compose = true; buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.core:core-ktx:1.13.1")
}
