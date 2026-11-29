// Interface do app (DIM0524). O código fica em commonMain e roda no desktop e no Android;
// o APK é gerado por :app-android.
//   Testes:          ./gradlew :app:jvmTest (inclui os testes de interface, que rodam no alvo desktop)
//   App no desktop:  ./gradlew :app:run
//   Hot reload:      ./gradlew :app:hotRunJvm

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization) // rotas da navegação são classes @Serializable
}

kotlin {
    jvm() // desktop, para testar e iterar sem emulador

    androidLibrary {
        namespace = "br.ufrn.fluxo.app"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources { enable = true } // leva os composeResources (fonte) para o APK
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":shared")) // mesmo domínio da api

            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.uiToolingPreview) // anotação @Preview no commonMain
            implementation(libs.navigation.compose)
            implementation(libs.material3.adaptive) // classe de largura da janela (layout em duas larguras)
            implementation(libs.compose.components.resources) // fonte Figtree em composeResources
            implementation(libs.ktor.client.core) // chama a api (DIM0547)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.lifecycle.viewmodel.compose) // ViewModel multiplataforma
            implementation(libs.lifecycle.runtime.compose) // collectAsStateWithLifecycle
            implementation(libs.koin.core) // as peças se montam num lugar só
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.serialization.json) // DTOs da api e o formato do cache
            implementation(libs.datastore.preferences.core) // a última lista, guardada no aparelho
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose) // seletor de arquivo do sistema
            implementation(libs.ktor.client.okhttp) // motor HTTP do Android
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            // Dispatchers.Main no desktop (a thread do Swing): o ViewModel e o collectAsStateWithLifecycle usam.
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.ktor.client.cio) // motor HTTP do desktop
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.compose.uiTest)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine) // testa a sequência de estados de um StateFlow
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs) // o Skia desenha a tela nos testes de interface
            implementation(libs.koin.test) // verify() confere as dependências dos módulos (só na JVM)
        }
    }
}

dependencies {
    // Usado pelo IDE para renderizar os @Preview a partir do alvo Android.
    androidRuntimeClasspath(libs.compose.uiTooling)
}

compose.resources {
    packageOfResClass = "br.ufrn.fluxo.recursos"
    publicResClass = false
}

compose.desktop {
    application {
        mainClass = "br.ufrn.fluxo.MainKt"
    }
}
