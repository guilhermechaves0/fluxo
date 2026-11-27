package br.ufrn.fluxo

import br.ufrn.fluxo.data.RepositorioDeTransacoesComCache
import br.ufrn.fluxo.data.RepositorioDeTransacoesEmMemoria
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.io.files.SystemTemporaryDirectory
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotNull

// Os módulos do Koin conseguem montar cada ViewModel? Se faltar uma definição, o teste acusa aqui e não
// com o app aberto.
@OptIn(ExperimentalCoroutinesApi::class)
class ModulosTest {
    @BeforeTest
    fun trocarMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    private val pastaTemporaria = SystemTemporaryDirectory.toString()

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
}
