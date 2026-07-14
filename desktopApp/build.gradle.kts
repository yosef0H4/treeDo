import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
}

kotlin {
    jvm("desktop") {
        compilations.all {
            compileTaskProvider.configure { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
        }
    }

    sourceSets {
        getByName("desktopMain") {
            dependencies {
                implementation(project(":shared"))
                implementation(compose.desktop.currentOs)
                implementation("org.jetbrains.compose.material3:material3:1.9.0")
                implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
                implementation("org.jetbrains.compose.components:components-resources:1.11.0")
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
                implementation(libs.androidx.lifecycle.viewmodel.compose)
                implementation(libs.androidx.lifecycle.runtime.compose)
                implementation(libs.ktor.client.cio)
                implementation(libs.sqldelight.jdbc.driver)
                implementation("org.slf4j:slf4j-simple:2.0.13")
            }
        }
        getByName("desktopTest") {
            dependencies {
                implementation("org.jetbrains.compose.ui:ui-test-junit4:1.11.0")
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.sqldelight.sqlite.driver)
            }
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "com.todo.desktop.generated.resources"
    generateResClass = org.jetbrains.compose.resources.ResourcesExtension.ResourceClassGeneration.Always
}

compose.desktop {
    application {
        mainClass = "com.todo.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.Msi, TargetFormat.Dmg)
            packageName = "treeDo"
            packageVersion = "1.0.0"
            description = "treeDo task app"
            linux {
                iconFile.set(project.file("src/main/resources/icon.png"))
            }
            // Windows (Msi) packaging scaffolding — build on Windows with:
            // ./gradlew :desktopApp:packageMsi
            windows {
                menuGroup = "treeDo"
                upgradeUuid = "c2e7a1d9-3f4b-4e6a-8c1d-2b9f0e5a7c3d"
            }
        }
    }
}

sqldelight {
    databases {
        create("TodoDatabase") {
            packageName.set("com.todo.db")
            srcDirs.setFrom("../shared/src/commonMain/sqldelight")
        }
    }
}
