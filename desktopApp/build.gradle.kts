import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinCompose)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":composeUi"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.jetbrains.lifecycle.viewmodel.compose)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.jetbrains.lifecycle.runtime.compose)
    @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
    testImplementation(compose.uiTest)
}

compose.desktop {
    application {
        mainClass = "org.fishingconditions.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "FishingConditions"
            packageVersion = "1.0.0"
            vendor = "Fishing Conditions"
            description = "Local-first fishing wind, tide, weather & river conditions"
            modules(
                "java.instrument",
                "java.management",
                "java.naming",
                "java.sql",
                "jdk.crypto.ec",
                "jdk.unsupported"
            )
            macOS {
                bundleID = "org.fishingconditions.desktop"
                dockName = "Fishing Conditions"
                iconFile.set(project.file("packaging/icons/app_icon.icns"))
                val macSigningIdentity = System.getenv("MACOS_SIGNING_IDENTITY")
                if (!macSigningIdentity.isNullOrBlank()) {
                    signing {
                        sign.set(true)
                        identity.set(macSigningIdentity)
                    }
                }
                val appleId = System.getenv("APPLE_NOTARIZATION_APPLE_ID")
                val applePassword = System.getenv("APPLE_NOTARIZATION_PASSWORD")
                val appleTeamId = System.getenv("APPLE_TEAM_ID")
                if (!appleId.isNullOrBlank() && !applePassword.isNullOrBlank() && !appleTeamId.isNullOrBlank()) {
                    notarization {
                        appleID.set(appleId)
                        password.set(applePassword)
                        teamID.set(appleTeamId)
                    }
                }
            }
            windows {
                iconFile.set(project.file("packaging/icons/app_icon.ico"))
                menu = true
                menuGroup = "Fishing Conditions"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "7a5c8f3b-4c2a-4c8d-9b3e-1f6c2e8a4d91"
            }
            linux {
                iconFile.set(project.file("src/main/resources/app_icon.png"))
            }
        }
    }
}
