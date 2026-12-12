pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "scout"

include(":engine")
include(":engine-cli")
include(":pack")
// The kennel Docker build has no Android SDK, so it leaves the app out.
if (System.getenv("KENNEL_ONLY") == null) include(":app")
include(":kennel")
