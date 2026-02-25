import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.2.20"
    id("org.jetbrains.compose") version "1.10.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.20"
}

/** 应用版本号，唯一来源：打包与界面显示均使用此值 */
val appVersion = "2.0.0"

kotlin {
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        val desktopMain by getting {
            kotlin.srcDir(layout.buildDirectory.dir("generated/version"))
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation("org.apache.poi:poi-ooxml:5.5.1")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
                implementation("org.jetbrains.skiko:skiko-awt")
            }
        }

        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test-junit"))
                implementation("org.apache.poi:poi-ooxml:5.5.1")
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.zhangping.excelgridexporter.MainKt"
        buildTypes.release.proguard {
            isEnabled.set(false)
        }
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe)
            packageName = "ExcelGridExporter"
            packageVersion = appVersion

            // 初期先选择稳定优先，避免打包后缺少 JDK module 导致 ClassNotFoundException
            includeAllModules = true
        }
    }
}

val generateVersion by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/version/com/zhangping/excelgridexporter").get().asFile
    val versionFile = outputDir.resolve("Version.kt")
    outputs.file(versionFile)
    doLast {
        outputDir.mkdirs()
        versionFile.writeText("""
            |package com.zhangping.excelgridexporter
            |
            |/** 由 build.gradle.kts 根据 appVersion 生成，界面显示用。 */
            |object Version {
            |    const val VERSION = "$appVersion"
            |}
        """.trimMargin())
    }
}
tasks.named("compileKotlinDesktop") { dependsOn(generateVersion) }

