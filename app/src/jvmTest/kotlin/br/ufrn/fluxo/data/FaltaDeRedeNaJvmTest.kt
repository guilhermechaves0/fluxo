package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import java.nio.channels.UnresolvedAddressException
import kotlin.test.Test
import kotlin.test.assertFailsWith

// Exceções de rede que só existem na JVM: o CIO lança a primeira quando o nome do servidor não resolve (e ela
// é uma IllegalArgumentException, não uma IOException), e o tempo esgotado vem do plugin HttpTimeout.
class FaltaDeRedeNaJvmTest {
    private fun repositorio(erro: () -> Throwable) =
        RepositorioDeTransacoesRemoto(HttpClient(MockEngine { throw erro() }) { configurarParaAApi() }, "http://api")

    @Test
    fun nomeQueNaoResolveViraSemConexao() = runTest {
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio { UnresolvedAddressException() }.listar() }
    }

    @Test
    fun tempoEsgotadoViraSemConexao() = runTest {
        val erro = { HttpRequestTimeoutException("http://api/contas", 1_000L) }
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio(erro).listar() }
    }

    @Test
    fun importacaoComNomeQueNaoResolveViraSemConexao() = runTest {
        val api = ApiDoFluxo("http://api", HttpClient(MockEngine { throw UnresolvedAddressException() }))
        assertFailsWith<FalhaNoRepositorio.SemConexao> { api.previa("a.ofx", byteArrayOf(1)) }
    }

    @Test
    fun importacaoNaoEngoleOCancelamento() = runTest {
        val api = ApiDoFluxo("http://api", HttpClient(MockEngine { throw CancellationException("cancelada") }))
        assertFailsWith<CancellationException> { api.previa("a.ofx", byteArrayOf(1)) }
    }
}
