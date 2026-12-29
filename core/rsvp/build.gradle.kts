plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:model"))
    testImplementation(project(":core:text"))
    testImplementation("junit:junit:4.13.2")
}
