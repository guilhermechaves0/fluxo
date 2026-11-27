package br.ufrn.fluxo.presentation.transacoes

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import br.ufrn.fluxo.dominio.Transacao

/**
 * Escolhe o que desenhar para cada estado da lista. Sem `else`: se surgir um quinto estado, o `when`
 * deixa de compilar até alguém decidir como mostrá-lo. A lista vazia usa a própria tela do mês, que
 * explica o que fazer e mantém o botão de lançar.
 */
@Composable
fun ListaConformeEstado(
    estado: EstadoDaLista,
    viewModel: TransacoesViewModel,
    largo: Boolean,
    aoAbrir: (id: String) -> Unit,
    aoAdicionar: () -> Unit,
    aoImportar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val tela = estado.tela) {
        EstadoTela.Carregando -> TelaCarregando(modifier)

        is EstadoTela.Erro -> TelaErro(tela.mensagem, aoTentarDeNovo = viewModel::carregar, modifier = modifier)

        EstadoTela.Vazio -> ComFaixa(estado, modifier) {
            TelaDoMes(estado, emptyList(), viewModel, largo, aoAbrir, aoAdicionar, aoImportar, it)
        }

        is EstadoTela.Sucesso -> ComFaixa(estado, modifier) {
            TelaDoMes(estado, tela.transacoes, viewModel, largo, aoAbrir, aoAdicionar, aoImportar, it)
        }
    }
}

// Põe a faixa dos dados guardados em cima da tela do mês, quando a lista é a guardada no aparelho.
@Composable
private fun ComFaixa(estado: EstadoDaLista, modifier: Modifier, tela: @Composable (Modifier) -> Unit) {
    Column(modifier) {
        if (estado.desatualizada) FaixaDeDadosGuardados()
        tela(Modifier.weight(1f))
    }
}

@Composable
private fun TelaDoMes(
    estado: EstadoDaLista,
    transacoes: List<Transacao>,
    viewModel: TransacoesViewModel,
    largo: Boolean,
    aoAbrir: (id: String) -> Unit,
    aoAdicionar: () -> Unit,
    aoImportar: () -> Unit,
    modifier: Modifier,
) {
    TelaTransacoes(
        transacoes = transacoes,
        mes = estado.mes,
        filtro = estado.filtro,
        categoria = estado.categoria,
        hoje = estado.hoje,
        aoTrocarMes = viewModel::trocarMes,
        aoTrocarFiltro = viewModel::trocarFiltro,
        aoTrocarCategoria = viewModel::trocarCategoria,
        aoAbrir = aoAbrir,
        aoAdicionar = aoAdicionar,
        modifier = modifier,
        largo = largo,
        aoImportar = aoImportar,
    )
}
