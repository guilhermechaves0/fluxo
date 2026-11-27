package br.ufrn.fluxo.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import br.ufrn.fluxo.data.RepositorioDeTransacoesEmMemoria
import br.ufrn.fluxo.data.transacoesDeExemplo
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dubles.ImportacaoSemUso
import br.ufrn.fluxo.moduloDeViewModels
import br.ufrn.fluxo.presentation.importacao.ArquivoEscolhido
import br.ufrn.fluxo.presentation.navegacao.FluxoNavegacao
import br.ufrn.fluxo.presentation.theme.FluxoTema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module

private class DonoDeViewModels : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/** Hoje, nos testes de interface: setembro de 2026, o mês das transações de exemplo. */
val HOJE_DOS_TESTES = LocalDate(2026, 9, 27)

/**
 * Monta o app com os ViewModels de verdade e os repositórios de teste no lugar dos de produção.
 * O `Dispatchers.Main` vira um despachante de teste que executa na hora, porque o ViewModel usa o
 * `viewModelScope`; quem chama restaura com `resetMain` no `@AfterTest`.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
fun ComposeUiTest.abrirAppDeTeste(
    transacoes: RepositorioDeTransacoes = RepositorioDeTransacoesEmMemoria(transacoesDeExemplo),
    importacao: RepositorioDeImportacao = ImportacaoSemUso,
    largo: Boolean = false,
    arquivoCompartilhado: ArquivoEscolhido? = null,
    aoCriarNavegacao: (NavHostController) -> Unit = {},
) {
    // O runComposeUiTest instala o próprio Main ao começar; o que vale é o que se instala depois dele.
    Dispatchers.setMain(UnconfinedTestDispatcher())
    val dublesDeDados = module {
        single { transacoes }
        single { importacao }
        single<Calendario> { Calendario { HOJE_DOS_TESTES } }
    }
    setContent {
        // O contexto do Koin é isolado: o global, que o KoinApplication usa, ficaria de um teste para o outro.
        // Sem um dono novo a cada teste, o desktop reaproveita os ViewModels do teste anterior.
        val dono = remember { DonoDeViewModels() }
        val navegacao = rememberNavController()
        aoCriarNavegacao(navegacao)
        CompositionLocalProvider(LocalViewModelStoreOwner provides dono) {
            KoinIsolatedContext(remember { koinApplication { modules(dublesDeDados, moduloDeViewModels) } }) {
                FluxoTema {
                    FluxoNavegacao(
                        navController = navegacao,
                        arquivoCompartilhado = arquivoCompartilhado,
                        largo = largo,
                    )
                }
            }
        }
    }
    waitForIdle() // deixa o ViewModel carregar e a tela receber o estado antes do primeiro teste de nó
}
