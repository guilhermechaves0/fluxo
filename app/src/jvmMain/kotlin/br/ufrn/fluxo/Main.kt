package br.ufrn.fluxo

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import br.ufrn.fluxo.presentation.FluxoApp
import java.io.File

/** O cache do desktop fica em `~/.fluxo`, na pasta do usuário. */
private fun pastaDeDados(): String = File(System.getProperty("user.home"), ".fluxo").apply { mkdirs() }.absolutePath

/** Janela do app no desktop, usada no desenvolvimento com hot reload. */
fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Fluxo") {
        FluxoApp(pastaDeDados = pastaDeDados())
    }
}
