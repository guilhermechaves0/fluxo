package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dominio.Categoria
import br.ufrn.fluxo.dominio.Tipo
import br.ufrn.fluxo.dominio.Transacao
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private const val URL = "http://api"
private val JSON_TIPO = headersOf(HttpHeaders.ContentType, "application/json")
private val PROBLEMA_TIPO = headersOf(HttpHeaders.ContentType, "application/problem+json")
private const val CONTA = """{"id":"c-1","nome":"Principal"}"""

private fun transacaoJson(n: Int): String {
    val resto = "\"data\":\"2026-09-06\",\"tipo\":\"DESPESA\",\"categoria\":\"Mercado\""
    return "{\"id\":\"t-$n\",\"descricao\":\"Item $n\",\"valorCentavos\":${n * 100},$resto}"
}

private fun pagina(itens: String, total: Int) = """{"itens":[$itens],"pagina":0,"tamanho":100,"total":$total}"""

// O repositório remoto com o MockEngine do Ktor: o servidor é uma função que recebe a requisição e responde.
class RepositorioDeTransacoesRemotoTest {
    private val requisicoes = mutableListOf<HttpRequestData>()

    private fun repositorio(resposta: MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        RepositorioDeTransacoesRemoto(
            HttpClient(
                MockEngine { requisicao ->
                    requisicoes += requisicao
                    resposta(requisicao)
                },
            ) { configurarParaAApi() },
            URL,
        )

    private fun MockRequestHandleScope.json(corpo: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(corpo, status, JSON_TIPO)

    @Test
    fun listaAsTransacoesDaContaEConverteParaODominio() = runTest {
        val repositorio = repositorio {
            when (it.url.encodedPath) {
                "/contas" -> json(pagina(CONTA, 1))
                else -> json(pagina(transacaoJson(1), 1))
            }
        }
        val listagem = repositorio.listar()
        val tomate = listagem.transacoes.single()
        assertEquals(
            Transacao("t-1", "Item 1", 100, LocalDate(2026, 9, 6), Tipo.DESPESA, Categoria("mercado", "Mercado")),
            tomate,
        )
        assertEquals(false, listagem.desatualizada)
        assertEquals(listOf("/contas", "/contas/c-1/transacoes"), requisicoes.map { it.url.encodedPath })
        assertEquals("Principal", requisicoes.first().url.parameters["nome"])
    }

    @Test
    fun criaAContaQuandoNaoExisteEGuardaOIdParaAsProximasChamadas() = runTest {
        val repositorio = repositorio {
            when {
                it.url.encodedPath == "/contas" && it.method == HttpMethod.Get -> json(pagina("", 0))
                it.url.encodedPath == "/contas" -> json(CONTA, HttpStatusCode.Created)
                else -> json(pagina("", 0))
            }
        }
        repositorio.listar()
        repositorio.listar()
        val criacoes = requisicoes.filter { it.method == HttpMethod.Post }
        assertEquals(1, criacoes.size)
        assertEquals("""{"nome":"Principal"}""", (criacoes.single().body as TextContent).text)
        // A conta foi procurada e criada uma vez só; a segunda listagem foi direto às transações.
        assertEquals(4, requisicoes.size)
        assertEquals("/contas/c-1/transacoes", requisicoes.last().url.encodedPath)
    }

    @Test
    fun contaComNomeParecidoNaoServe() = runTest {
        val outra = """{"id":"c-9","nome":"Principal 2"}"""
        val repositorio = repositorio {
            when {
                it.url.encodedPath == "/contas" && it.method == HttpMethod.Get -> json(pagina(outra, 1))
                it.url.encodedPath == "/contas" -> json(CONTA, HttpStatusCode.Created)
                else -> json(pagina("", 0))
            }
        }
        repositorio.listar()
        assertEquals("/contas/c-1/transacoes", requisicoes.last().url.encodedPath)
    }

    @Test
    fun contaComOutraCaixaDeLetrasServe() = runTest {
        val minuscula = """{"id":"c-5","nome":"principal"}"""
        val repositorio = repositorio {
            when {
                it.url.encodedPath == "/contas" && it.method == HttpMethod.Get -> json(pagina(minuscula, 1))
                it.url.encodedPath == "/contas" -> json(CONTA, HttpStatusCode.Conflict)
                else -> json(pagina("", 0))
            }
        }
        repositorio.listar()
        assertEquals("/contas/c-5/transacoes", requisicoes.last().url.encodedPath)
        assertTrue(requisicoes.none { it.method == HttpMethod.Post })
    }

    @Test
    fun idRepetidoEntreAsPaginasApareceUmaVezSo() = runTest {
        val repositorio = repositorio {
            if (it.url.encodedPath == "/contas") {
                json(pagina(CONTA, 1))
            } else if (it.url.parameters["pagina"] == "0") {
                json(pagina((1..100).joinToString(",", transform = ::transacaoJson), 101))
            } else {
                // O t-100 desceu da página 0 para a 1 porque entrou uma gravação no meio.
                json(pagina((100..101).joinToString(",", transform = ::transacaoJson), 101))
            }
        }
        val ids = repositorio.listar().transacoes.map { it.id }
        assertEquals(101, ids.size)
        assertEquals(ids.distinct(), ids)
    }

    @Test
    fun percorreAsPaginasAteJuntarTodasAsTransacoes() = runTest {
        val repositorio = repositorio {
            if (it.url.encodedPath == "/contas") {
                json(pagina(CONTA, 1))
            } else if (it.url.parameters["pagina"] == "0") {
                json(pagina((1..100).joinToString(",", transform = ::transacaoJson), 150))
            } else {
                json(pagina((101..150).joinToString(",", transform = ::transacaoJson), 150))
            }
        }
        val listagem = repositorio.listar()
        assertEquals(150, listagem.transacoes.size)
        assertEquals("t-150", listagem.transacoes.last().id)
        assertEquals("100", requisicoes.last().url.parameters["tamanho"])
    }

    @Test
    fun adicionarFazUmPostPorTransacaoSemMandarOId() = runTest {
        val repositorio = repositorio {
            when {
                it.url.encodedPath == "/contas" -> json(pagina(CONTA, 1))
                else -> json(transacaoJson(7), HttpStatusCode.Created)
            }
        }
        val novas = listOf(
            Transacao(
                "manual-1",
                "Livro",
                6_000,
                LocalDate(2026, 8, 15),
                Tipo.DESPESA,
                Categoria("mercado", "Mercado"),
            ),
            Transacao("manual-2", "Salário", 450_000, LocalDate(2026, 8, 5), Tipo.RECEITA),
        )
        repositorio.adicionar(novas)
        val posts = requisicoes.filter { it.method == HttpMethod.Post }
        assertEquals(2, posts.size)
        assertEquals("/contas/c-1/transacoes", posts.first().url.encodedPath)
        assertEquals(
            """{"descricao":"Livro","valorCentavos":6000,"data":"2026-08-15","tipo":"DESPESA","categoria":"Mercado"}""",
            (posts.first().body as TextContent).text,
        )
        assertEquals(
            """{"descricao":"Salário","valorCentavos":450000,"data":"2026-08-05","tipo":"RECEITA"}""",
            (posts.last().body as TextContent).text,
        )
    }

    @Test
    fun erro500ViraRespostaInvalidaComOStatus() = runTest {
        val repositorio = repositorio {
            if (it.url.encodedPath ==
                "/contas"
            ) {
                json(pagina(CONTA, 1))
            } else {
                respond("falhou", HttpStatusCode.InternalServerError)
            }
        }
        val falha = assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
        assertEquals("status 500", falha.message)
    }

    @Test
    fun erro4xxDaApiLevaODetalheDoProblem() = runTest {
        val corpo = """{"type":"x","title":"Dado inválido","status":422,"detail":"O valor é positivo."}"""
        val repositorio = repositorio { respond(corpo, HttpStatusCode.UnprocessableEntity, PROBLEMA_TIPO) }
        val falha = assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
        assertEquals("status 422: O valor é positivo.", falha.message)
    }

    @Test
    fun jsonForaDoFormatoViraRespostaInvalida() = runTest {
        val repositorio = repositorio { json("""{"itens":"isto não é uma lista"}""") }
        assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
    }

    @Test
    fun transacaoComDataInvalidaViraRespostaInvalida() = runTest {
        val ruim = """{"id":"t-1","descricao":"X","valorCentavos":100,"data":"ontem","tipo":"DESPESA"}"""
        val repositorio = repositorio {
            if (it.url.encodedPath ==
                "/contas"
            ) {
                json(pagina(CONTA, 1))
            } else {
                json(pagina(ruim, 1))
            }
        }
        assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
    }

    @Test
    fun respostaQueNaoEJsonViraRespostaInvalida() = runTest {
        val repositorio =
            repositorio { respond("<html></html>", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html")) }
        assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
    }

    @Test
    fun falhaDeConexaoViraSemConexaoComOEndereco() = runTest {
        val repositorio = repositorio { throw IOException("recusada") }
        val falha = assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio.listar() }
        assertTrue(URL in falha.message!!)
    }

    @Test
    fun falhaDeConexaoAoAdicionarTambemViraSemConexao() = runTest {
        val repositorio = repositorio { throw IOException("recusada") }
        val nova = Transacao("m-1", "Livro", 100, LocalDate(2026, 9, 1), Tipo.DESPESA)
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio.adicionar(listOf(nova)) }
    }

    @Test
    fun excecaoInesperadaTambemViraFalhaDoDominio() = runTest {
        val repositorio = repositorio { throw IllegalStateException("algo que ninguém previu") }
        val falha = assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
        // A mensagem vai para a tela: nada do texto interno da exceção, que fica só como causa.
        assertEquals("falha não prevista", falha.message)
        assertEquals("algo que ninguém previu", falha.cause?.message)
    }

    @Test
    fun cancelamentoDaCorrotinaPassaSemVirarFalha() = runTest {
        val repositorio = repositorio { throw CancellationException("cancelada") }
        assertFailsWith<CancellationException> { repositorio.listar() }
    }

    @Test
    fun conexaoQueCaiAoLerOCorpoDoErroViraSemConexao() = runTest {
        // O corpo da resposta de erro falha de verdade na leitura: a conexão caiu, não é resposta inválida.
        val corpo = ByteChannel().apply { cancel(IOException("a conexão caiu")) }
        val repositorio = repositorio { respond(corpo, HttpStatusCode.InternalServerError) }
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio.listar() }
    }
}
