package br.ufrn.fluxo

import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull

// Os módulos do Koin conseguem montar cada ViewModel? Se faltar uma definição, o teste acusa aqui e não
// com o app aberto.
@OptIn(ExperimentalCoroutinesApi::class)
class ModulosTest {
    @BeforeTest
    fun trocarMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restaurarMain() = Dispatchers.resetMain()

    @Test
    fun osModulosMontamTodosOsViewModels() {
        val koin = koinApplication { modules(modulosDoFluxo) }.koin
        assertNotNull(koin.get<TransacoesViewModel>())
        assertNotNull(koin.get<ImportacaoViewModel>())
        assertNotNull(koin.get<LancamentoViewModel>())
        koin.close()
    }
}
