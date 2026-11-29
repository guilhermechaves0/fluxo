package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.Extrato
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.Serializable

private const val TEMPO_MAXIMO_MS = 30_000L

/** Cliente da api. Recebe o HttpClient de fora para que os testes usem o MockEngine do Ktor. */
class ApiDoFluxo(private val url: String = enderecoDaApi, private val cliente: HttpClient = clientePadrao()) :
    RepositorioDeImportacao {
    /** Envia o extrato e devolve as transações que ele geraria. A api não grava nada nesta chamada. */
    override suspend fun previa(nomeDoArquivo: String, conteudo: ByteArray): Extrato {
        val resposta = enviar(nomeDoArquivo, conteudo)
        if (!resposta.status.isSuccess()) throw FalhaNoRepositorio.RespostaInvalida(detalhe(resposta))
        // SerializationException é uma IllegalArgumentException, então o catch cobre JSON fora do
        // formato e transação com dado inválido (data, tipo ou valor).
        return try {
            val corpo = JsonDaApi.decodeFromString<PreviaJson>(resposta.bodyAsText())
            Extrato(
                origem = corpo.origem,
                transacoes = corpo.transacoes.map { it.paraDominio() },
                ignorados = corpo.ignorados.map { it.motivo },
            )
        } catch (e: IllegalArgumentException) {
            throw FalhaNoRepositorio.RespostaInvalida("A api respondeu algo que o app não entende.", e)
        }
    }

    private suspend fun enviar(nomeDoArquivo: String, conteudo: ByteArray): HttpResponse = try {
        cliente.submitFormWithBinaryData(
            "$url/importacoes/previa",
            formData {
                append(
                    "arquivo",
                    conteudo,
                    Headers.build { append(HttpHeaders.ContentDisposition, "filename=\"$nomeDoArquivo\"") },
                )
            },
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw semConexao(e)
    } catch (e: IllegalArgumentException) {
        // O CIO do desktop lança UnresolvedAddressException (uma IllegalArgumentException) quando o nome não resolve.
        throw if (e.indicaFaltaDeRede()) semConexao(e) else e
    }

    private fun semConexao(causa: Throwable) =
        FalhaNoRepositorio.SemConexao("Não consegui falar com a api em $url. Ela está rodando?", causa)

    // Erros vêm como application/problem+json (RFC 9457); o texto do campo detail vai para a tela.
    private suspend fun detalhe(resposta: HttpResponse): String =
        runCatching { JsonDaApi.decodeFromString<ProblemaJson>(resposta.bodyAsText()).detail }.getOrNull()
            ?: "A api respondeu ${resposta.status.value}."
}

private fun clientePadrao() = HttpClient {
    install(ContentNegotiation) { json(JsonDaApi) }
    install(HttpTimeout) { requestTimeoutMillis = TEMPO_MAXIMO_MS }
}

@Serializable
private data class PreviaJson(
    val origem: String,
    val transacoes: List<TransacaoDto>,
    val ignorados: List<IgnoradoJson> = emptyList(),
)

@Serializable
private data class IgnoradoJson(val posicao: Int, val motivo: String)

@Serializable
private data class ProblemaJson(val detail: String? = null)
