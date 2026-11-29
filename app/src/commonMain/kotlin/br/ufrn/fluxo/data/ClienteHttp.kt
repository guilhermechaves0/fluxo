package br.ufrn.fluxo.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

private const val TEMPO_DE_CONEXAO_MS = 3_000L
private const val TEMPO_DA_RESPOSTA_MS = 15_000L

/** O JSON da api: campo novo que o app não conhece não derruba a leitura. */
internal val JsonDaApi = Json { ignoreUnknownKeys = true }

/**
 * O cliente HTTP do app. Sem motor explícito: cada plataforma usa o que está no classpath (OkHttp no
 * Android, CIO no desktop). Com `expectSuccess`, 4xx e 5xx viram exceção em vez de corpo para ler. Os
 * tempos curtos fazem a falta de rede virar [br.ufrn.fluxo.domain.FalhaNoRepositorio.SemConexao] logo,
 * e a tela mostra os dados guardados sem a pessoa esperar meio minuto.
 */
fun criarClienteHttp(): HttpClient = HttpClient { configurarParaAApi() }

/** A configuração do cliente, à parte para que os testes a usem com o MockEngine no lugar do motor de rede. */
internal fun HttpClientConfig<*>.configurarParaAApi() {
    expectSuccess = true
    install(ContentNegotiation) { json(JsonDaApi) }
    install(HttpTimeout) {
        connectTimeoutMillis = TEMPO_DE_CONEXAO_MS
        requestTimeoutMillis = TEMPO_DA_RESPOSTA_MS
    }
}
