pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

// Optional engine experiment: pass -Pmultbox.geckoview=true to add GeckoView (see docs/ENGINE_TEST.md).
val geckoViewEnabled = providers.gradleProperty("multbox.geckoview").orNull == "true"

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        if (geckoViewEnabled) {
            maven("https://maven.mozilla.org/maven2/") {
                content { includeGroup("org.mozilla.geckoview") }
            }
        }
    }
}

rootProject.name = "Multbox"
include(":app")
