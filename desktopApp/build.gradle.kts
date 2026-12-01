import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "com.zxtzxeditor.app.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Exe, TargetFormat.Rpm)
            packageName = "TZX Editor"
            packageVersion = "1.0.1"
            linux {
                iconFile.set(
                    project.file("src/main/resources/icon.png")
                )
            }
            windows {
                iconFile.set(
                    project.file("src/main/resources/icon.ico")
                )
                perUserInstall = true
                shortcut = true
                menu = true
                dirChooser = true
            }
        }
    }
}