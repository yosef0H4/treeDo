rootProject.name = "todo"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":shared")
include(":server")
include(":androidApp")
include(":wearApp")
include(":desktopApp")
include(":desktopTui")
