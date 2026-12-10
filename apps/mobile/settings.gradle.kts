rootProject.name = "Knotes"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        // Huawei HMS ML Kit (on-device text recognition for devices without Google services).
        maven("https://developer.huawei.com/repo/") {
            mavenContent { includeGroupAndSubgroups("com.huawei") }
        }
    }
}

include(":androidApp")
include(":shared")