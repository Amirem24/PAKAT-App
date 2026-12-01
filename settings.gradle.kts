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
        // org.fossify:mmslib (the MMS library Fossify Messages ships) is
        // published through JitPack from FossifyOrg/mmslib — the same
        // repository Fossify's own build uses. M2a MMS spike decision.
        maven { url = uri("https://www.jitpack.io") }
    }
}

rootProject.name = "PAKAT"
include(":app")
include(":core:domain")
include(":core:data")
include(":core:telephony")
include(":core:designsystem")
