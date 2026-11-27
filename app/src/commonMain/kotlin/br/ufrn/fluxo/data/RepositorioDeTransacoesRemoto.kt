package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao
import io.ktor.client.HttpClient
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.ContentConvertException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException
import kotlinx.serialization.Serializable

private const val TAMANHO_DA_PAGINA = 100
private const val NOME_DA_CONTA = "Principal"
private const val MENSAGEM_INESPERADA = "falha não prevista"

/**
 * As transações na api do Fluxo. O app trabalha com uma conta só: o repositório procura a conta pelo
 * nome, cria se ela não existir e guarda o id para as chamadas seguintes. As exceções do Ktor saem como
 * [FalhaNoRepositorio]: o resto do app não conhece o Ktor.
 */
class RepositorioDeTransacoesRemoto(
    private val cliente: HttpClient,
    private val url: String,
    private val nomeDaConta: String = NOME_DA_CONTA,
) : RepositorioDeTransacoes {
    private val trava = Mutex()
    private var contaId: String? = null

    override suspend fun listar(): Listagem = traduzindoFalhas {
        val conta = idDaConta()
        val todas = mutableListOf<Transacao>()
        var pagina = 0
        do {
            val resposta = cliente.get("$url/contas/$conta/transacoes") {
                parameter("pagina", pagina)
                parameter("tamanho", TAMANHO_DA_PAGINA)
            }.body<PaginaDto<TransacaoDto>>()
            todas += resposta.itens.map { it.paraDominio() }
            pagina++
        } while (resposta.itens.isNotEmpty() && todas.size < resposta.total)
        // Se outra gravação acontece entre duas páginas, o mesmo id pode vir duas vezes; o id é chave da lista.
        Listagem(todas.distinctBy { it.id })
    }

    /** Um POST por transação. Se um falhar, os anteriores já ficaram na api. */
    override suspend fun adicionar(novas: List<Transacao>) = traduzindoFalhas {
        val conta = idDaConta()
        novas.forEach { nova ->
            cliente.post("$url/contas/$conta/transacoes") {
                contentType(ContentType.Application.Json)
                setBody(nova.paraNovoDto())
            }.body<TransacaoDto>()
        }
    }

    // O id fica guardado depois da primeira vez; a trava evita criar a conta duas vezes
    // se duas chamadas chegarem juntas.
    private suspend fun idDaConta(): String = trava.withLock {
        contaId ?: (acharConta() ?: criarConta()).also { contaId = it }
    }

    // O filtro `nome` da api é "contém"; só vale a conta de nome igual, sem diferenciar maiúsculas (a api não
    // diferencia: criar "Principal" com "principal" já existente dá 409).
    private suspend fun acharConta(): String? {
        var pagina = 0
        do {
            val resposta = cliente.get("$url/contas") {
                parameter("nome", nomeDaConta)
                parameter("pagina", pagina)
                parameter("tamanho", TAMANHO_DA_PAGINA)
            }.body<PaginaDto<ContaDto>>()
            resposta.itens.firstOrNull { it.nome.equals(nomeDaConta, ignoreCase = true) }?.let { return it.id }
            pagina++
        } while (resposta.itens.isNotEmpty() && pagina * TAMANHO_DA_PAGINA < resposta.total)
        return null
    }

    private suspend fun criarConta(): String = cliente.post("$url/contas") {
        contentType(ContentType.Application.Json)
        setBody(NovaContaDto(nomeDaConta))
    }.body<ContaDto>().id

    // Exceção de biblioteca vira falha do domínio: sem rede, é SemConexao; o resto, RespostaInvalida. Nada
    // escapa como outra exceção (o app não cai), e o cancelamento da corrotina passa sem ser tocado.
    @Suppress("TooGenericExceptionCaught") // a última rede de segurança: nada além de FalhaNoRepositorio sai daqui
    private suspend fun <T> traduzindoFalhas(chamada: suspend () -> T): T = try {
        chamada()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw semConexao(e) // inclui a que vem ao ler o corpo da resposta
    } catch (e: ResponseException) {
        throw FalhaNoRepositorio.RespostaInvalida(descreverErro(e), e)
    } catch (e: ContentConvertException) {
        throw FalhaNoRepositorio.RespostaInvalida("JSON fora do formato", e)
    } catch (e: NoTransformationFoundException) {
        throw FalhaNoRepositorio.RespostaInvalida("a resposta não é JSON", e)
    } catch (e: IllegalArgumentException) {
        // SerializationException é uma IllegalArgumentException, e uma transação com data, tipo ou valor
        // inválido também: o JSON está bem formado, mas o conteúdo não serve. A exceção do CIO para um
        // nome que não resolve também é uma, e essa é falta de rede.
        throw if (e.indicaFaltaDeRede()) {
            semConexao(
                e,
            )
        } else {
            FalhaNoRepositorio.RespostaInvalida("JSON fora do formato", e)
        }
    } catch (e: Exception) {
        throw FalhaNoRepositorio.RespostaInvalida(MENSAGEM_INESPERADA, e)
    }

    private fun semConexao(causa: Throwable) =
        FalhaNoRepositorio.SemConexao("Não consegui falar com a api em $url. Ela está rodando?", causa)

    // A api responde erro em application/problem+json; o campo detail diz o que houve.
    private suspend fun descreverErro(e: ResponseException): String {
        val status = e.response.status.value
        // Ler o corpo do erro pode falhar (a conexão cai no meio): sem detalhe, fica só o status.
        val detalhe = try {
            JsonDaApi.decodeFromString<ProblemaDto>(e.response.bodyAsText()).detail
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return if (detalhe.isNullOrBlank()) "status $status" else "status $status: $detalhe"
    }
}

@Serializable
private data class ProblemaDto(val detail: String? = null)
