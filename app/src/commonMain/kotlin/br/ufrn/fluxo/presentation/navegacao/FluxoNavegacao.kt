package br.ufrn.fluxo.presentation.navegacao

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import br.ufrn.fluxo.data.categoriasDeExemplo
import br.ufrn.fluxo.presentation.detalhe.TelaDetalheTransacao
import br.ufrn.fluxo.presentation.importacao.ArquivoEscolhido
import br.ufrn.fluxo.presentation.importacao.EstadoDaImportacao
import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.importacao.TelaImportacao
import br.ufrn.fluxo.presentation.importacao.rememberEscolhaDeArquivo
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.lancamento.TelaNovaTransacao
import br.ufrn.fluxo.presentation.transacoes.AvisoDeFalha
import br.ufrn.fluxo.presentation.transacoes.EstadoTela
import br.ufrn.fluxo.presentation.transacoes.ListaConformeEstado
import br.ufrn.fluxo.presentation.transacoes.OrigemDoSalvo
import br.ufrn.fluxo.presentation.transacoes.TelaCarregando
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import org.koin.compose.viewmodel.koinViewModel

/**
 * Grafo de navegação do app.
 *
 * O estado mora nos ViewModels, acima do NavHost, para que as telas vejam as mesmas transações: a lista do mês
 * e os filtros em [transacoes], o passo da importação em [importacao]. Cada tela lê o estado com
 * `collectAsStateWithLifecycle` e devolve os eventos por lambdas; nenhuma conhece o NavController. Os testes
 * passam [largo] para ter largura fixa e trocam os repositórios no módulo do Koin.
 */
@Composable
fun FluxoNavegacao(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    transacoes: TransacoesViewModel = koinViewModel(),
    importacao: ImportacaoViewModel = koinViewModel(),
    arquivoCompartilhado: ArquivoEscolhido? = null,
    largo: Boolean = false,
) {
    val lista by transacoes.estado.collectAsStateWithLifecycle()
    val passoDaImportacao by importacao.estado.collectAsStateWithLifecycle()
    val escolherArquivo = rememberEscolhaDeArquivo { arquivo -> arquivo?.let(importacao::importar) }

    // Extrato recebido pelo "Compartilhar" de outro app: abre direto na importação.
    LaunchedEffect(arquivoCompartilhado) {
        arquivoCompartilhado?.let {
            navController.navigate(ImportarExtrato)
            importacao.importar(it)
        }
    }

    // A gravação termina no ViewModel e avisa pelo estado, com a origem dela: aqui se fecha só a tela de quem
    // gravou (o formulário ou a importação), se a pessoa ainda estiver nela, e o sinal é consumido. Uma gravação
    // da importação que falhou no meio faz a importação recomeçar. Assim nenhum callback fica preso a um
    // NavController antigo se a Activity for recriada no meio da gravação.
    LaunchedEffect(lista.salvo, lista.gravacaoParcial) {
        val destino = navController.currentDestination
        val naImportacao = destino?.hasRoute<ImportarExtrato>() == true
        val noFormulario = destino?.hasRoute<NovaTransacao>() == true
        if (naImportacao && (lista.gravacaoParcial || lista.salvo == OrigemDoSalvo.IMPORTACAO)) importacao.reiniciar()
        if (naImportacao && lista.salvo == OrigemDoSalvo.IMPORTACAO) navController.popBackStack()
        if (noFormulario && lista.salvo == OrigemDoSalvo.FORMULARIO) navController.popBackStack()
        if (lista.salvo != null || lista.gravacaoParcial) transacoes.consumirSalvo()
    }

    // O aviso de falha (salvar que não deu) fica por cima de qualquer tela, sem tirar nada de lugar.
    Box(modifier) {
        NavHost(navController, startDestination = ListaDeTransacoes, modifier = Modifier.fillMaxSize()) {
            composable<ListaDeTransacoes> {
                ListaConformeEstado(
                    estado = lista,
                    viewModel = transacoes,
                    largo = largo,
                    aoAbrir = { id -> navController.navigate(DetalheDaTransacao(id)) },
                    aoAdicionar = { navController.navigate(NovaTransacao) },
                    aoImportar = {
                        importacao.reiniciar()
                        navController.navigate(ImportarExtrato)
                    },
                )
            }
            composable<ImportarExtrato> {
                TelaImportacao(
                    estado = passoDaImportacao,
                    aoEscolherArquivo = escolherArquivo,
                    aoConfirmar = {
                        (passoDaImportacao as? EstadoDaImportacao.Previa)?.let {
                            transacoes.adicionarImportadas(it.novas)
                        }
                    },
                    salvando = lista.salvando,
                    aoVoltar = { navController.popBackStack() },
                )
            }
            composable<DetalheDaTransacao>(
                deepLinks = listOf(navDeepLink<DetalheDaTransacao>(basePath = ENDERECO_DO_DETALHE)),
            ) { entrada ->
                val rota = entrada.toRoute<DetalheDaTransacao>()
                // Num deep link a partir do app fechado, a lista ainda está chegando:
                // não dá para dizer "não encontrada".
                if (lista.tela == EstadoTela.Carregando) {
                    TelaCarregando()
                } else {
                    TelaDetalheTransacao(
                        transacao = lista.transacoes.find { it.id == rota.id },
                        aoVoltar = { navController.popBackStack() },
                    )
                }
            }
            composable<NovaTransacao> {
                val formulario: LancamentoViewModel = koinViewModel()
                val rascunho by formulario.rascunho.collectAsStateWithLifecycle()
                TelaNovaTransacao(
                    rascunho = rascunho,
                    categorias = categoriasDeExemplo,
                    aoMudar = formulario::mudar,
                    aoSalvar = { transacoes.adicionar(rascunho) },
                    salvando = lista.salvando,
                    aoVoltar = { navController.popBackStack() },
                )
            }
        }
        lista.aviso?.let { aviso ->
            AvisoDeFalha(
                aviso,
                aoFechar = transacoes::dispensarAviso,
                Modifier.align(Alignment.BottomCenter).padding(16.dp),
            )
        }
    }
}
