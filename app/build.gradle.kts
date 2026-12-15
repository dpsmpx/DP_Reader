plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.dpsmpx.dpreader"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.dpsmpx.dpreader"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.1.0-dev.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    val releaseStore = System.getenv("DP_RELEASE_KEYSTORE")
    val releasePassword = System.getenv("KEYSTORE_PASSWORD")
    val releaseAlias = System.getenv("KEY_ALIAS")
    val releaseKeyPassword = System.getenv("KEY_PASSWORD")
    val signingValues = listOf(releaseStore, releasePassword, releaseAlias, releaseKeyPassword)
    if (signingValues.any { !it.isNullOrBlank() }) {
        require(signingValues.all { !it.isNullOrBlank() }) { "Incomplete release signing configuration" }
        signingConfigs.create("production") {
            storeFile = file(releaseStore!!)
            storePassword = releasePassword
            keyAlias = releaseAlias
            keyPassword = releaseKeyPassword
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("production")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:text"))
    implementation(project(":core:rsvp"))
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
