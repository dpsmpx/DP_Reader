// Route known Google artifacts only to Google Maven. Kotlin/AGP versions remain pinned.
// Google-hosted Maven Central mirror avoids direct Central throttling on CI.
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.google\\.(android|testing)\\..*")
            }
        }
        if (providers.gradleProperty("dp.centralMirror").orNull == "true") {
            maven {
                name = "CentralGoogleMirror"
                url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            }
        } else {
            mavenCentral()
        }
    }
    // Both plugin families publish their implementation modules to
    // Google Maven or Central. Avoid Plugin Portal redirects to Central.
    resolutionStrategy {
        eachPlugin {
            when (requested.id.id) {
                "com.android.application" -> useModule("com.android.tools.build:gradle:" + requested.version)
                "org.jetbrains.kotlin.android", "org.jetbrains.kotlin.jvm" ->
                    useModule("org.jetbrains.kotlin:kotlin-gradle-plugin:" + requested.version)
            }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("androidx\\..*")
                includeGroupByRegex("com\\.google\\.(android|testing)\\..*")
            }
        }
        if (providers.gradleProperty("dp.centralMirror").orNull == "true") {
            maven {
                name = "CentralGoogleMirror"
                url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            }
        } else {
            mavenCentral()
        }
    }
}
rootProject.name = "DP Reader"
include(":app", ":core:model", ":core:text", ":core:rsvp")
