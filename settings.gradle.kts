rootProject.name = "treeDo"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        // Kotlin/Wasm's optimizer is published as a GitHub release archive rather than Maven
        // metadata. Keep the mapping here so Gradle resolves it like every other dependency.
        ivy {
            name = "binaryenReleases"
            url = uri("https://github.com/WebAssembly/binaryen/releases/download")
            patternLayout {
                artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]")
            }
            metadataSources {
                artifact()
            }
            content {
                includeModule("com.github.webassembly", "binaryen")
            }
        }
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
