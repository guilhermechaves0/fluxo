package br.ufrn.fluxo.presentation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration

// Os estados da lista do mês vistos pela interface: carregando, erro com Tentar de novo e vazio.
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class EstadosDaTelaTest {
    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    @Test
    fun enquantoACargaNaoTerminaOIndicadorTemDescricaoParaOLeitorDeTela() = runComposeUiTest {
        // Com 500 ms de demora e o relógio do teste parado, a lista fica em Carregando.
        abrirAppDeTeste(transacoes = RepositorioDeTransacoesFalso())
        onNodeWithContentDescription("Carregando transações").assertIsDisplayed()
    }

    @Test
    fun erroMostraAMensagemEOBotaoTentarDeNovoRecarregaALista() = runComposeUiTest {
        val repositorio =
            RepositorioDeTransacoesFalso(transacoesDeExemplo, FalhaNoRepositorio.SemConexao(), Duration.ZERO)
        abrirAppDeTeste(transacoes = repositorio)
        onNodeWithText("Sem conexão com o servidor. Confira a rede e tente de novo.").assertIsDisplayed()
        onNodeWithText("Tentar de novo").assertIsEnabled()
        repositorio.falha = null
        onNodeWithText("Tentar de novo").performClick()
        onNodeWithText("Padaria").assertIsDisplayed()
        onNodeWithText("Saíram R\$ 1.882,15", substring = true).assertIsDisplayed()
    }

    @Test
    fun respostaInvalidaMostraOutraMensagem() = runComposeUiTest {
        val falha = FalhaNoRepositorio.RespostaInvalida("status 500")
        abrirAppDeTeste(transacoes = RepositorioDeTransacoesFalso(falha = falha, demora = Duration.ZERO))
        onNodeWithText("O servidor respondeu algo inesperado (status 500).").assertIsDisplayed()
    }

    @Test
    fun listaVaziaExplicaOQueFazerEMantemOBotaoDeLancar() = runComposeUiTest {
        abrirAppDeTeste(transacoes = RepositorioDeTransacoesFalso(demora = Duration.ZERO))
        onNodeWithText("Nenhuma transação em setembro de 2026. Lance com o + ou importe o extrato.")
            .assertIsDisplayed()
        onNodeWithContentDescription("Adicionar transação").assertIsDisplayed()
    }
}
