package br.ufrn.fluxo.presentation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigation.NavHostController
import androidx.navigation.NavUri
import br.ufrn.fluxo.data.ApiDoFluxo
import br.ufrn.fluxo.data.RepositorioDeTransacoesEmMemoria
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao
import br.ufrn.fluxo.presentation.importacao.ArquivoEscolhido
import br.ufrn.fluxo.presentation.importacao.EstadoDaImportacao
import br.ufrn.fluxo.presentation.importacao.TelaImportacao
import br.ufrn.fluxo.presentation.navegacao.DetalheDaTransacao
import br.ufrn.fluxo.presentation.theme.FluxoTema
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

// Testes de interface: montam o app, agem como o usuário e conferem a árvore de semântica, a
// mesma que o TalkBack usa. Os elementos são achados pelo texto visível ou pela descrição.
// Rodam no alvo desktop, com ./gradlew :app:jvmTest.
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class TelasTest {
    private lateinit var navegacao: NavHostController

    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    private fun ComposeUiTest.abrirApp() = abrirAppDeTeste { navegacao = it }

    private fun ComposeUiTest.abrirFormulario() {
        abrirApp()
        onNodeWithContentDescription("Adicionar transação").performClick()
    }

    @Test
    fun listaMostraOQueSaiuEOQueEntrouEOMesComoCabecalho() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Saíram R\$ 1.882,15", substring = true).assertIsDisplayed()
        onNodeWithText("entraram R\$ 5.300,00", substring = true).assertIsDisplayed()
        onNodeWithText("Setembro de 2026").assert(isHeading())
        onNodeWithText("10 de setembro").assert(isHeading())
    }

    @Test
    fun filtroDeReceitasEscondeAsDespesas() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Entradas").performClick()
        onNodeWithText("Salário").assertIsDisplayed()
        onNodeWithText("Aluguel").assertDoesNotExist()
    }

    @Test
    fun cartaoAbreODetalheEVoltarRetornaParaALista() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Padaria").performClick()
        onNode(isHeading()).assertTextEquals("Padaria")
        onNodeWithText("Alimentação").assertIsDisplayed()
        onNodeWithText("Voltar").performClick()
        onNodeWithText("Saíram R\$ 1.882,15", substring = true).assertIsDisplayed()
    }

    @Test
    fun rotaComIdAbreADespesaCertaEIdInexistenteAvisa() = runComposeUiTest {
        abrirApp()
        runOnIdle { navegacao.navigate(DetalheDaTransacao(id = "t-03")) }
        onNode(isHeading()).assertTextEquals("Supermercado")
        runOnIdle { navegacao.navigate(DetalheDaTransacao(id = "nao-existe")) }
        onNode(isHeading()).assertTextEquals("Transação não encontrada")
    }

    @Test
    fun deepLinkAbreODetalhePeloEnderecoEOVoltarLevaParaALista() = runComposeUiTest {
        abrirApp()
        runOnIdle { navegacao.navigate(NavUri("fluxo://transacao/t-03")) }
        onNode(isHeading()).assertTextEquals("Supermercado")
        onNodeWithText("Voltar").performClick()
        onNodeWithText("Saíram R\$", substring = true).assertIsDisplayed()
    }

    @Test
    fun linhaETotalDoDiaDizemSeOValorEhGastoOuEntradaParaOLeitorDeTela() = runComposeUiTest {
        abrirApp()
        // O valor da linha vira "gasto de" ou "entrada de" no nó da própria linha, o que o TalkBack lê.
        onNodeWithContentDescription("gasto de R\$ 45,90", substring = true)
            .assert(hasText("Padaria") and hasClickAction())
        // O Salário e o dia 5 ficam no fim da lista, que pode passar da janela de teste.
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Salário"))
        onNodeWithContentDescription("entrada de R\$ 4.500,00", substring = true).assert(hasText("Salário"))
        // O dia 5 tem o Salário e o Aluguel: o saldo de R$ 3.000,00 é de entrada.
        onNodeWithContentDescription("entraram R\$ 3.000,00", substring = true)
            .assert(isHeading() and hasText("5 de setembro"))
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Padaria"))
        onNodeWithText("Padaria").performClick()
        onNode(isHeading()).assertTextEquals("Padaria")
        onNodeWithContentDescription("gasto de R\$ 45,90", substring = true).assertExists()
    }

    @Test
    fun salvarComecaDesabilitadoEValorInvalidoMostraMensagem() = runComposeUiTest {
        abrirFormulario()
        onNodeWithText("Salvar").assertIsNotEnabled()
        onNodeWithText("Descrição").performTextInput("Farmácia")
        onNodeWithText("Valor").performTextInput("abc")
        onNodeWithText("Digite um valor como 45,90.").assertIsDisplayed()
        onNodeWithText("Salvar").assertIsNotEnabled()
    }

    @Test
    fun despesaValidaESalvaEApareceNaLista() = runComposeUiTest {
        abrirFormulario()
        onNodeWithText("Descrição").performTextInput("Farmácia")
        onNodeWithText("Valor").performTextInput("37,90")
        onNodeWithText("Mercado").performScrollTo().performClick()
        onNodeWithText("Salvar").performScrollTo().assertIsEnabled().performClick()
        onNodeWithText("Farmácia").assertIsDisplayed()
        onNodeWithText("Saíram R\$ 1.920,05", substring = true).assertIsDisplayed()
    }

    @Test
    fun receitaNaoPedeCategoria() = runComposeUiTest {
        abrirFormulario()
        onNodeWithText("Categoria").assertIsDisplayed()
        onNodeWithText("Receita").performClick()
        onNodeWithText("Categoria").assertDoesNotExist()
    }

    @Test
    fun importarExtratoAbreATelaEVoltaParaALista() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Importar extrato").performClick()
        onNode(isHeading()).assertTextEquals("Importar extrato")
        onNodeWithText("Escolher arquivo").assertIsEnabled()
        onNodeWithText("Voltar").performClick()
        onNodeWithText("Saíram R\$ 1.882,15", substring = true).assertIsDisplayed()
    }

    @Test
    fun previaMostraOQueEhNovoEConfirma() = runComposeUiTest {
        var confirmou = false
        val previa =
            EstadoDaImportacao.Previa(
                nomeDoArquivo = "extrato.ofx",
                origem = "Nubank",
                novas = transacoesDeExemplo.take(2),
                repetidas = 1,
                ignoradas = emptyList(),
            )
        setContent {
            FluxoTema {
                TelaImportacao(previa, aoEscolherArquivo = {}, aoConfirmar = { confirmou = true }, aoVoltar = {})
            }
        }
        onNodeWithText("Nubank · extrato.ofx", substring = true).assertIsDisplayed()
        onNodeWithText("2 lançamentos novos, 1 já estava na lista", substring = true).assertIsDisplayed()
        onNodeWithText("Salário").assertIsDisplayed()
        onNodeWithText("Importar 2 lançamentos").performClick()
        assertTrue(confirmou)
    }

    @Test
    fun falhaNaLeituraMostraAMensagemEDeixaTentarDeNovo() = runComposeUiTest {
        setContent {
            FluxoTema {
                TelaImportacao(
                    EstadoDaImportacao.Falha("o cabeçalho \"a, b\" não tem colunas que eu reconheça"),
                    aoEscolherArquivo = {},
                    aoConfirmar = {},
                    aoVoltar = {},
                )
            }
        }
        onNodeWithText("não tem colunas que eu reconheça", substring = true).assertIsDisplayed()
        onNodeWithText("Escolher outro arquivo").assertIsEnabled()
    }

    @Test
    fun extratoCompartilhadoPorOutroAppAbreNaImportacaoEEntraNaLista() = runComposeUiTest {
        val previa =
            """{"formato":"CSV","origem":"Banco do Brasil","transacoes":[{"id":"imp-bancodobrasil-1",""" +
                """"descricao":"CONTA DE LUZ","valorCentavos":18990,"data":"2026-09-20","tipo":"DESPESA"}],"ignorados":[]}"""
        val api =
            ApiDoFluxo(
                url = "http://api",
                cliente =
                HttpClient(
                    MockEngine {
                        respond(previa, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ),
            )
        abrirAppDeTeste(
            importacao = api,
            arquivoCompartilhado = ArquivoEscolhido("extrato-bb.csv", "Data;Valor".encodeToByteArray()),
        ) { navegacao = it }
        waitUntil(timeoutMillis = TEMPO_DA_API_MS) {
            onAllNodesWithText("Importar 1 lançamento").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Banco do Brasil · extrato-bb.csv", substring = true).assertIsDisplayed()
        onNodeWithText("Importar 1 lançamento").performClick()
        onNodeWithText("CONTA DE LUZ").assertIsDisplayed()
        onNodeWithText("Saíram R\$ 2.072,05", substring = true).assertIsDisplayed()
    }

    @Test
    fun gravacaoDaImportacaoQueFalhaVoltaAoInicioEAvisaQueAlgumasPodemTerEntrado() = runComposeUiTest {
        val previa =
            """{"formato":"CSV","origem":"Banco do Brasil","transacoes":[{"id":"imp-bancodobrasil-1",""" +
                """"descricao":"CONTA DE LUZ","valorCentavos":18990,"data":"2026-09-20","tipo":"DESPESA"}],"ignorados":[]}"""
        val api = ApiDoFluxo(
            url = "http://api",
            cliente = HttpClient(
                MockEngine {
                    respond(previa, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                },
            ),
        )
        val semGravar = object : RepositorioDeTransacoes {
            override suspend fun listar() = Listagem(transacoesDeExemplo)

            override suspend fun adicionar(novas: List<Transacao>) = throw FalhaNoRepositorio.SemConexao()
        }
        abrirAppDeTeste(
            transacoes = semGravar,
            importacao = api,
            arquivoCompartilhado = ArquivoEscolhido("extrato-bb.csv", "Data;Valor".encodeToByteArray()),
        ) { navegacao = it }
        waitUntil(timeoutMillis = TEMPO_DA_API_MS) {
            onAllNodesWithText("Importar 1 lançamento").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Importar 1 lançamento").performClick()
        waitUntil(timeoutMillis = TEMPO_DA_API_MS) {
            onAllNodesWithText("Escolher arquivo").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("podem ter sido gravadas", substring = true).assertIsDisplayed()
    }

    @Test
    fun trocarDeMesMostraSoAsTransacoesESaldoDaqueleMes() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Setembro de 2026").assertIsDisplayed()
        onNodeWithContentDescription("Mês anterior").performClick()
        onNodeWithText("Agosto de 2026").assertIsDisplayed()
        onNodeWithText("Nada entrou nem saiu em agosto de 2026.").assertIsDisplayed()
        onNodeWithText("Nenhuma transação em agosto de 2026", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("Próximo mês").performClick()
        onNodeWithText("Saíram R\$ 1.882,15", substring = true).assertIsDisplayed()
    }

    @Test
    fun lancarNumaDataDeOutroMesMostraEsseMes() = runComposeUiTest {
        abrirFormulario()
        onNodeWithText("Descrição").performTextInput("Livro")
        onNodeWithText("Valor").performTextInput("60")
        onNodeWithText("Data").performTextClearance()
        onNodeWithText("Data").performTextInput("15/08/2026")
        onNodeWithText("Mercado").performScrollTo().performClick()
        onNodeWithText("Salvar").performScrollTo().performClick()
        onNodeWithText("Agosto de 2026").assertIsDisplayed()
        onNodeWithText("Livro").assertIsDisplayed()
        onNodeWithText("Saíram R\$ 60,00").assertIsDisplayed()
    }

    @Test
    fun tocarNumaCategoriaFiltraAListaETocarDeNovoVoltaATudo() = runComposeUiTest {
        abrirApp()
        onNodeWithText("Moradia 80%").performClick()
        onNodeWithText("Aluguel").assertIsDisplayed()
        onNodeWithText("Supermercado").assertDoesNotExist()
        onNodeWithText("Moradia 80%").performClick()
        onNodeWithText("Supermercado").assertIsDisplayed()
    }

    @Test
    fun barraDizOsGastosPorCategoriaParaOLeitorDeTela() = runComposeUiTest {
        abrirApp()
        onNodeWithContentDescription(
            "Gastos por categoria: Moradia 80%, Mercado 17%, Alimentação 2%, Transporte 1%",
        ).assertExists()
    }

    @Test
    fun janelaLargaMostraOPainelDoMesAoLadoDaLista() = runComposeUiTest {
        abrirAppDeTeste(largo = true) { navegacao = it }
        // A linha do painel junta nome, valor e percentual; o percentual só existe no painel.
        onNode(hasText("Moradia") and hasText("80%")).assertIsDisplayed()
        onNodeWithText("Padaria").assertIsDisplayed()
        onNode(hasText("Mercado") and hasText("17%")).performClick()
        onNodeWithText("Supermercado").assertIsDisplayed()
        onNodeWithText("Aluguel").assertDoesNotExist()
    }

    @Test
    fun appComecaVazioESemTransacoesDeExemplo() = runComposeUiTest {
        abrirAppDeTeste(transacoes = RepositorioDeTransacoesEmMemoria())
        onNodeWithText("Nada entrou nem saiu em setembro de 2026.").assertIsDisplayed()
        onNodeWithText("Nenhuma transação em setembro de 2026", substring = true).assertIsDisplayed()
        onNodeWithText("Aluguel").assertDoesNotExist()
    }

    private companion object {
        const val TEMPO_DA_API_MS = 5_000L
    }
}
