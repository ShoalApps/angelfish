pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // The shared library is on the organisation's website, whose address changes if the
        // organisation is renamed. Builds on GitHub look there first, then at the original address.
        listOfNotNull(System.getenv("GITHUB_REPOSITORY_OWNER")?.lowercase(), "shoalapps").distinct().forEach { owner ->
            maven("https://$owner.github.io/shoal-common/") {
                content { includeGroup("io.github.shoalapps.common") }
            }
        }
        maven("https://jitpack.io")
    }
}

rootProject.name = "Tube"
include(":app")
