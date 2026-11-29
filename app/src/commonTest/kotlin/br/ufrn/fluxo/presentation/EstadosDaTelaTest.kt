package br.ufrn.fluxo.presentation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import br.ufrn.fluxo.presentation.transacoes.TEXTO_DOS_DADOS_GUARDADOS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration

// Os estados da lista do mês vistos pela interface: carregando, erro com Tentar de novo, vazio, dados guardados
// e o aviso de falha ao salvar.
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
            RepositorioDeTransacoesFalso(transacoesDeExemplo, FalhaNoRepositorio.SemConexao(), demora = Duration.ZERO)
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

    @Test
    fun listaGuardadaNoAparelhoMostraAFaixaDeSemConexaoEOsDados() = runComposeUiTest {
        val repositorio =
            RepositorioDeTransacoesFalso(transacoesDeExemplo, desatualizada = true, demora = Duration.ZERO)
        abrirAppDeTeste(transacoes = repositorio)
        onNodeWithText(TEXTO_DOS_DADOS_GUARDADOS).assertIsDisplayed()
        onNodeWithText("Padaria").assertIsDisplayed()
    }

    @Test
    fun falhaAoSalvarMantemOFormularioEMostraOAvisoQueSeFecha() = runComposeUiTest {
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo, demora = Duration.ZERO)
        abrirAppDeTeste(transacoes = repositorio)
        onNodeWithContentDescription("Adicionar transação").performClick()
        onNodeWithText("Descrição").performTextInput("Farmácia")
        onNodeWithText("Valor").performTextInput("37,90")
        onNodeWithText("Mercado").performScrollTo().performClick()
        repositorio.falha = FalhaNoRepositorio.SemConexao()
        onNodeWithText("Salvar").performScrollTo().performClick()
        onNodeWithText("Sem conexão: não consegui salvar", substring = true).assertIsDisplayed()
        onNodeWithText("Salvar").assertIsEnabled() // o formulário continua aberto, com o que foi digitado
        onNodeWithText("Fechar").performClick()
        onNodeWithText("Sem conexão: não consegui salvar", substring = true).assertDoesNotExist()
    }
}
