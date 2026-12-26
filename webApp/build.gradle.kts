import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Ecranele aplicației Android sunt compilate și pentru web, ca să arate și să funcționeze la fel.
// Clasele Android / Firebase de care au nevoie sunt în src/ecrane, iar cele java.* pentru browser în src/wasmJsMain/kotlin/java.
val ecraneAndroid by tasks.registering(Sync::class) {
    from("../app/src/main/java/com/example/sistem_gestiune_fabrica/screens") {
        exclude("LoginScreen.kt", "ScalareEcran.kt", "MeniuPrincipal.kt", "DrepturiUtilizatoriScreen.kt")
        // Spațierea suplimentară a fontului există doar pe Android
        filter { linie: String -> linie.replace("includeFontPadding = false", "null, null") }
        filteringCharset = "UTF-8"
    }
    inputs.file("build.gradle.kts") // la schimbarea filtrului de mai sus se refac toate fișierele
    into(layout.buildDirectory.dir("generated/ecraneAndroid"))
}

kotlin {
    // 1. Configurare Web (WasmJs) - Existentă
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            val projectRootDir = project.rootDir.path
            val projectDirPath = project.projectDir.path
            commonWebpackConfig {
                outputFileName = "webApp.js"
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    static = (static ?: mutableListOf()).apply {
                        add(projectRootDir)
                        add(projectDirPath)
                    }
                }
            }
        }
        binaries.executable()
    }

    // 2. Activare țintă pentru Windows/Desktop (JVM)
    jvm("desktop")

    sourceSets {
        val surseEcrane = files("src/ecrane/kotlin", ecraneAndroid.map { it.destinationDir })
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)

            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
        }

        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
            implementation(npm("firebase", "12.19.0"))
            implementation(npm("jspdf", "4.2.1"))
        }
        wasmJsMain { kotlin.srcDir(surseEcrane) }

        // 3. Dependențe specifice pentru rularea pe Windows
        val desktopMain by getting {
            kotlin.srcDir(surseEcrane)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.client.cio)
            }
        }
    }
}

// 4. Configurare pentru împachetarea și crearea executabilului de Windows (.exe)
compose.desktop {
    application {
        mainClass = "MainKt" // Numele fișierului tău Kotlin care conține funcția main()

        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "SistemGestionareFabrica"
            packageVersion = "1.0.0"

            windows {
                menu = true         // Adaugă aplicația în Start Menu după instalare
                shortcut = true     // Creează scurtătură pe Desktop
            }
        }
    }
}
