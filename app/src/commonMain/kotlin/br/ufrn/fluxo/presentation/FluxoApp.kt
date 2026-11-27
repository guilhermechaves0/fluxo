package br.ufrn.fluxo.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowSizeClass
import br.ufrn.fluxo.modulosDoFluxo
import br.ufrn.fluxo.presentation.importacao.ArquivoEscolhido
import br.ufrn.fluxo.presentation.navegacao.FluxoNavegacao
import br.ufrn.fluxo.presentation.theme.FluxoTema
import org.koin.compose.KoinApplication

/**
 * Raiz do app no desktop e no Android. Main.kt e MainActivity só chamam esta função.
 *
 * Aplica o tema e afasta o conteúdo das barras do sistema. O estado fica nos ViewModels e a navegação em
 * [FluxoNavegacao]. [pastaDeDados] é onde o cache grava os arquivos. [arquivoCompartilhado] é o extrato
 * que outro app mandou pelo "Compartilhar".
 */
@Composable
fun FluxoApp(pastaDeDados: String, arquivoCompartilhado: ArquivoEscolhido? = null) {
    // O Koin monta os repositórios e os ViewModels; tudo abaixo deste bloco os enxerga.
    KoinApplication(application = { modules(modulosDoFluxo(pastaDeDados)) }) {
        FluxoTema {
            Surface(Modifier.fillMaxSize()) {
                // A janela decide o layout pela largura, não pela orientação: a partir da classe média
                // (600 dp, celular deitado, tablet, desktop), o resumo do mês vira um painel ao lado da lista.
                val largura = currentWindowAdaptiveInfo().windowSizeClass
                FluxoNavegacao(
                    modifier = Modifier.safeDrawingPadding(),
                    arquivoCompartilhado = arquivoCompartilhado,
                    largo = largura.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND),
                )
            }
        }
    }
}
