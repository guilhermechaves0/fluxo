package br.ufrn.fluxo

import br.ufrn.fluxo.data.RepositorioDeTransacoesComCache
import br.ufrn.fluxo.data.RepositorioDeTransacoesEmMemoria
import br.ufrn.fluxo.data.configurarParaAApi
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dubles.apagarPastasDeTeste
import br.ufrn.fluxo.dubles.pastaDeTeste
import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlinx.io.files.SystemTemporaryDirectory
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull

// Os módulos do Koin conseguem montar cada ViewModel? Se faltar uma definição, o teste acusa aqui e não
// com o app aberto.
@OptIn(ExperimentalCoroutinesApi::class)
class ModulosTest {
    @BeforeTest
    fun trocarMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restaurarMain() {
        Dispatchers.resetMain()
        apagarPastasDeTeste()
    }

    private val pastaTemporaria = SystemTemporaryDirectory.toString()

    // Troca só o HttpClient do módulo de produção, para o servidor ser uma função do teste.
    private fun clienteCom(resposta: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = module {
        single { HttpClient(MockEngine { resposta(it) }) { configurarParaAApi() } }
    }

    private companion object {
        const val CONTA_PRINCIPAL = """{"itens":[{"id":"c-1","nome":"Principal"}],"total":1}"""
        const val PAGINA_VAZIA = """{"itens":[],"total":0}"""
    }

    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun oRepositorioDeTransacoesDeProducaoEORemotoComCache() {
        val koin = koinApplication { modules(modulosDoFluxo(pastaTemporaria)) }.koin
        assertIs<RepositorioDeTransacoesComCache>(koin.get<RepositorioDeTransacoes>())
        koin.close()
    }

    // O repositório de produção chamaria a rede ao criar o ViewModel; aqui entra o de memória no lugar dele.
    @Test
    fun osModulosMontamTodosOsViewModels() {
        val emMemoria = module { single<RepositorioDeTransacoes> { RepositorioDeTransacoesEmMemoria() } }
        val koin = koinApplication { modules(modulosDoFluxo(pastaTemporaria) + emMemoria) }.koin
        assertNotNull(koin.get<TransacoesViewModel>())
        assertNotNull(koin.get<ImportacaoViewModel>())
        assertNotNull(koin.get<LancamentoViewModel>())
        koin.close()
    }

    // O que o módulo de produção entrega: sem nada na api e sem nada guardado, o app começa vazio, sem as
    // transações de exemplo (TelasTest só prova isso para o repositório que o próprio teste injeta).
    @Test
    fun oRepositorioDeProducaoComAApiVaziaEntregaListaVazia() = runTest {
        val apiVazia = clienteCom {
            val corpo = if (it.url.encodedPath == "/contas") CONTA_PRINCIPAL else PAGINA_VAZIA
            respond(corpo, HttpStatusCode.OK, json)
        }
        val koin = koinApplication { modules(modulosDoFluxo(pastaDeTeste()) + apiVazia) }.koin
        val listagem = koin.get<RepositorioDeTransacoes>().listar()
        assertEquals(emptyList(), listagem.transacoes)
        assertEquals(false, listagem.desatualizada)
        koin.close()
    }

    @Test
    fun oRepositorioDeProducaoSemApiESemCacheFalhaEmVezDeInventarDados() = runTest {
        val foraDoAr = clienteCom { throw IOException("recusada") }
        val koin = koinApplication { modules(modulosDoFluxo(pastaDeTeste()) + foraDoAr) }.koin
        assertFailsWith<FalhaNoRepositorio.SemConexao> { koin.get<RepositorioDeTransacoes>().listar() }
        koin.close()
    }
}
