package br.ufrn.fluxo.presentation.importacao

import app.cash.turbine.test
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.Extrato
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class ImportacaoViewModelTest {
    private val arquivo = ArquivoEscolhido("extrato.ofx", byteArrayOf(1))

    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    // Dublê da importação: devolve o extrato (ou a falha) depois de 500 ms de "rede" virtual.
    private fun importacao(resposta: () -> Extrato) = object : RepositorioDeImportacao {
        override suspend fun previa(nomeDoArquivo: String, conteudo: ByteArray): Extrato {
            delay(500)
            return resposta()
        }
    }

    @Test
    fun importarPassaPorLendoEChegaNaPreviaSemOQueJaExiste() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val extrato = Extrato("Nubank", transacoesDeExemplo.take(2) + transacoesDeExemplo[5], emptyList())
        val vm = ImportacaoViewModel(importacao { extrato }, RepositorioDeTransacoesFalso(transacoesDeExemplo.take(1)))
        vm.estado.test {
            assertEquals(EstadoDaImportacao.Inicial, awaitItem())
            vm.importar(arquivo)
            assertEquals(EstadoDaImportacao.Lendo("extrato.ofx"), awaitItem())
            val previa = assertIs<EstadoDaImportacao.Previa>(awaitItem())
            assertEquals(2, previa.novas.size)
            assertEquals(1, previa.repetidas)
        }
    }

    @Test
    fun falhaDaApiViraAMensagemDaTelaEReiniciarVoltaAoInicio() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = ImportacaoViewModel(
            importacao { throw FalhaNoRepositorio.SemConexao("Não consegui falar com a api.") },
            RepositorioDeTransacoesFalso(),
        )
        vm.estado.test {
            skipItems(1)
            vm.importar(arquivo)
            skipItems(1) // Lendo
            assertEquals(EstadoDaImportacao.Falha("Não consegui falar com a api."), awaitItem())
            vm.reiniciar()
            assertEquals(EstadoDaImportacao.Inicial, awaitItem())
        }
    }

    @Test
    fun reiniciarCancelaALeituraEmCursoEUmaPreviaVelhaNaoVoltaPorCima() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val extrato = Extrato("Nubank", transacoesDeExemplo.take(2), emptyList())
        val vm = ImportacaoViewModel(importacao { extrato }, RepositorioDeTransacoesFalso())
        vm.importar(arquivo)
        vm.reiniciar()
        advanceUntilIdle()
        assertEquals(EstadoDaImportacao.Inicial, vm.estado.value)
    }

    @Test
    fun segundaLeituraCancelaAPrimeira() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var chamadas = 0
        val vm = ImportacaoViewModel(
            importacao { Extrato("Banco ${++chamadas}", transacoesDeExemplo.take(1), emptyList()) },
            RepositorioDeTransacoesFalso(),
        )
        vm.importar(arquivo)
        vm.importar(arquivo)
        advanceUntilIdle()
        assertEquals("Banco 1", assertIs<EstadoDaImportacao.Previa>(vm.estado.value).origem)
    }

    @Test
    fun repetidaEReconhecidaPeloConteudoMesmoComIdNovoDadoPelaApi() = runTest {
        val noExtrato = transacoesDeExemplo[2].copy(id = "imp-banco-1")
        val aApiDeuOutroId = transacoesDeExemplo[2].copy(id = "9f2c")
        val previa =
            montarPrevia("a.ofx", Extrato("Banco", listOf(noExtrato, noExtrato), emptyList()), listOf(aApiDeuOutroId))
        assertEquals(1, previa.repetidas) // um existente cobre um só; o segundo igual do extrato é novo
        assertEquals(1, previa.novas.size)
    }
}
