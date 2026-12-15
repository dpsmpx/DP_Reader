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
        versionCode = 5
        versionName = "0.1.0-dev.5"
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

// Only packages covered by the offline NOTICE may enter the release runtime.
// Build/test modules do not ship in this APK and remain inventoried separately.
tasks.register("auditReleaseRuntime") {
    val runtime = configurations.named("releaseRuntimeClasspath")
    val output = layout.buildDirectory.file("reports/dependencies/release-runtime.txt")
    outputs.file(output)
    // Resolve each invocation: never accept a stale inventory when the graph changes.
    outputs.upToDateWhen { false }
    doLast {
        val modules = runtime.get().incoming.resolutionResult.allComponents.mapNotNull {
            (it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier)?.let { id ->
                "${id.group}:${id.module}:${id.version}"
            }
        }.toSortedSet()
        val allowed = setOf(
            "org.jetbrains.kotlin:kotlin-stdlib:2.2.21",
            "org.jetbrains.kotlin:kotlin-stdlib-common:2.2.21",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.2.0",
            "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.0",
            "org.jetbrains:annotations:13.0",
            "org.jetbrains:annotations:23.0.0"
        )
        val target = output.get().asFile
        target.parentFile.mkdirs()
        target.writeText(modules.joinToString("\n", postfix = "\n"))
        check(modules.isNotEmpty()) { "Empty external runtime inventory" }
        check((modules - allowed).isEmpty()) { "Runtime license review required: ${modules - allowed}" }
    }
}
