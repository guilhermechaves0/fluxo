package br.ufrn.fluxo.presentation.transacoes

import app.cash.turbine.test
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dominio.Categoria
import br.ufrn.fluxo.dominio.Mes
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import br.ufrn.fluxo.presentation.lancamento.RascunhoTransacao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// O ViewModel observado como um Flow, com o Turbine: cada awaitItem() é o próximo estado emitido, na ordem,
// então o teste vê também o estado intermediário (Carregando). O tempo é virtual: os 500 ms de "rede" do
// dublê não são esperados de verdade.
@OptIn(ExperimentalCoroutinesApi::class)
class TransacoesViewModelTest {
    private val setembro = Mes(2026, 9)

    // O viewModelScope usa o Dispatchers.Main; aqui ele vira um despachante que divide o relógio do runTest.
    private fun TestScope.usarRelogioDoTeste() = Dispatchers.setMain(StandardTestDispatcher(testScheduler))

    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    private fun viewModel(repositorio: RepositorioDeTransacoesFalso) =
        TransacoesViewModel(repositorio, Calendario { LocalDate(2026, 9, 27) })

    @Test
    fun carregarPassaPorCarregandoEChegaASucesso() = runTest {
        usarRelogioDoTeste()
        viewModel(RepositorioDeTransacoesFalso(transacoesDeExemplo)).estado.test {
            assertEquals(EstadoTela.Carregando, awaitItem().tela)
            val tela = assertIs<EstadoTela.Sucesso>(awaitItem().tela)
            assertEquals(transacoesDeExemplo.size, tela.transacoes.size)
        }
    }

    @Test
    fun semNenhumaTransacaoViraVazio() = runTest {
        usarRelogioDoTeste()
        viewModel(RepositorioDeTransacoesFalso()).estado.test {
            assertEquals(EstadoTela.Carregando, awaitItem().tela)
            assertEquals(EstadoTela.Vazio, awaitItem().tela)
        }
    }

    @Test
    fun semConexaoViraErroComMensagemPropria() = runTest {
        usarRelogioDoTeste()
        viewModel(RepositorioDeTransacoesFalso(falha = FalhaNoRepositorio.SemConexao())).estado.test {
            assertEquals(EstadoTela.Carregando, awaitItem().tela)
            val erro = assertIs<EstadoTela.Erro>(awaitItem().tela)
            assertTrue("Sem conexão" in erro.mensagem)
        }
    }

    @Test
    fun respostaInvalidaViraOutroErro() = runTest {
        usarRelogioDoTeste()
        val falha = FalhaNoRepositorio.RespostaInvalida("status 500")
        viewModel(RepositorioDeTransacoesFalso(falha = falha)).estado.test {
            skipItems(1) // Carregando
            val erro = assertIs<EstadoTela.Erro>(awaitItem().tela)
            assertTrue("inesperado" in erro.mensagem && "status 500" in erro.mensagem)
        }
    }

    @Test
    fun tentarDeNovoDepoisDoErro() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo, FalhaNoRepositorio.SemConexao())
        val vm = viewModel(repositorio)
        vm.estado.test {
            skipItems(1) // Carregando
            assertIs<EstadoTela.Erro>(awaitItem().tela)
            repositorio.falha = null
            vm.carregar()
            assertEquals(EstadoTela.Carregando, awaitItem().tela)
            assertIs<EstadoTela.Sucesso>(awaitItem().tela)
        }
        assertEquals(2, repositorio.chamadasDeListar)
    }

    @Test
    fun trocarDeMesLimpaACategoriaEMantemAsTransacoes() = runTest {
        usarRelogioDoTeste()
        val vm = viewModel(RepositorioDeTransacoesFalso(transacoesDeExemplo))
        vm.estado.test {
            skipItems(2) // Carregando, Sucesso
            vm.trocarCategoria("moradia")
            assertEquals("moradia", awaitItem().categoria)
            vm.trocarMes(setembro.anterior())
            val agosto = awaitItem()
            assertEquals(Mes(2026, 8), agosto.mes)
            assertEquals(null, agosto.categoria)
            assertEquals(transacoesDeExemplo.size, agosto.transacoes.size)
        }
    }

    @Test
    fun adicionarGuardaALancamentoEVaiParaOMesDela() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso()
        val vm = viewModel(repositorio)
        var salvou = false
        vm.estado.test {
            skipItems(2) // Carregando, Vazio
            val rascunho = RascunhoTransacao("Livro", "60", "15/08/2026", categoria = Categoria("mercado", "Mercado"))
            vm.adicionar(rascunho) { salvou = true }
            advanceUntilIdle()
            val depois = expectMostRecentItem()
            assertEquals(Mes(2026, 8), depois.mes)
            assertEquals("manual-1", depois.transacoes.single().id)
        }
        assertTrue(salvou)
        assertEquals(1, repositorio.guardadas.size)
    }

    @Test
    fun listaGuardadaNoAparelhoChegaMarcadaComoDesatualizada() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo, desatualizada = true)
        viewModel(repositorio).estado.test {
            skipItems(1) // Carregando
            val estado = awaitItem()
            assertIs<EstadoTela.Sucesso>(estado.tela)
            assertTrue(estado.desatualizada)
        }
    }

    @Test
    fun listaDoServidorNaoVemMarcadaComoDesatualizada() = runTest {
        usarRelogioDoTeste()
        viewModel(RepositorioDeTransacoesFalso(transacoesDeExemplo)).estado.test {
            skipItems(1)
            assertEquals(false, awaitItem().desatualizada)
        }
    }

    @Test
    fun falhaAoSalvarMantemAListaNaTelaEMostraUmAviso() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo)
        val vm = viewModel(repositorio)
        var salvou = false
        vm.estado.test {
            skipItems(2) // Carregando, Sucesso
            repositorio.falha = FalhaNoRepositorio.SemConexao()
            vm.adicionar(RascunhoTransacao("Livro", "60", "15/09/2026", categoria = Categoria("a", "A"))) {
                salvou = true
            }
            val estado = awaitItem()
            // Os dados continuam; só o aviso aparece.
            assertEquals(transacoesDeExemplo.size, assertIs<EstadoTela.Sucesso>(estado.tela).transacoes.size)
            assertTrue("Sem conexão: não consegui salvar" in estado.aviso.orEmpty())
        }
        assertEquals(false, salvou)
    }

    @Test
    fun respostaInvalidaAoSalvarTemOutroAviso() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo)
        val vm = viewModel(repositorio)
        vm.estado.test {
            skipItems(2)
            repositorio.falha = FalhaNoRepositorio.RespostaInvalida("status 422: O valor é positivo.")
            vm.adicionar(RascunhoTransacao("Livro", "60", "15/09/2026", categoria = Categoria("a", "A"))) {}
            val aviso = awaitItem().aviso.orEmpty()
            assertTrue("não aceitou" in aviso && "status 422" in aviso)
        }
    }

    @Test
    fun dispensarOAvisoLimpaAMensagem() = runTest {
        usarRelogioDoTeste()
        val repositorio = RepositorioDeTransacoesFalso(transacoesDeExemplo)
        val vm = viewModel(repositorio)
        vm.estado.test {
            skipItems(2)
            repositorio.falha = FalhaNoRepositorio.SemConexao()
            vm.adicionar(RascunhoTransacao("Livro", "60", "15/09/2026", categoria = Categoria("a", "A"))) {}
            assertTrue(awaitItem().aviso != null)
            vm.dispensarAviso()
            assertEquals(null, awaitItem().aviso)
        }
    }
}
