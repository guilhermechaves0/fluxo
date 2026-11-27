package br.ufrn.fluxo.presentation.transacoes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** O texto da faixa de dados guardados. Os testes procuram por ele. */
const val TEXTO_DOS_DADOS_GUARDADOS = "Sem conexão: mostrando os dados guardados"

/** Avisa que a lista é a última guardada no aparelho, porque o servidor não respondeu. Anunciada ao aparecer. */
@Composable
fun FaixaDeDadosGuardados(modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            TEXTO_DOS_DADOS_GUARDADOS,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

/** Falha que não derruba a tela, como a de salvar: aparece por cima, e a pessoa fecha quando leu. */
@Composable
fun AvisoDeFalha(mensagem: String, aoFechar: () -> Unit, modifier: Modifier = Modifier) {
    Snackbar(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        action = { TextButton(onClick = aoFechar) { Text("Fechar") } },
    ) {
        Text(mensagem)
    }
}
