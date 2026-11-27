package br.ufrn.fluxo.presentation.transacoes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Mes
import br.ufrn.fluxo.dominio.Transacao
import br.ufrn.fluxo.dominio.mesDoAno
import br.ufrn.fluxo.presentation.lancamento.RascunhoTransacao
import br.ufrn.fluxo.presentation.lancamento.paraTransacao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado da lista do mês. Fica acima da navegação, então a lista, o detalhe, o formulário e a importação
 * enxergam as mesmas transações. O repositório chega pelo construtor.
 */
class TransacoesViewModel(private val repositorio: RepositorioDeTransacoes, calendario: Calendario) : ViewModel() {
    private val hoje = calendario.hoje()
    private var proximoId = 1

    // Só o ViewModel altera o estado; a tela enxerga um StateFlow.
    private val _estado = MutableStateFlow(EstadoDaLista(EstadoTela.Carregando, hoje.mesDoAno, hoje))
    val estado: StateFlow<EstadoDaLista> = _estado.asStateFlow()

    init {
        carregar()
    }

    /** Busca a lista no repositório, passando por Carregando. Também é o Tentar de novo da tela de erro. */
    fun carregar() {
        _estado.update { it.copy(tela = EstadoTela.Carregando) }
        viewModelScope.launch { atualizar { } }
    }

    fun trocarMes(mes: Mes) = _estado.update { it.copy(mes = mes, categoria = null) } // cada mês tem as suas categorias

    fun trocarFiltro(filtro: FiltroTransacoes) = _estado.update { it.copy(filtro = filtro) }

    fun trocarCategoria(categoria: String?) = _estado.update { it.copy(categoria = categoria) }

    /** Lança o que foi digitado no formulário e vai para o mês do lançamento. Chama [aoSalvar] se deu certo. */
    fun adicionar(rascunho: RascunhoTransacao, aoSalvar: () -> Unit) {
        val nova = rascunho.paraTransacao(id = "manual-$proximoId") ?: return
        proximoId++
        guardar(listOf(nova), aoSalvar)
    }

    /** Acrescenta as transações de uma importação confirmada e vai para o mês da mais recente. */
    fun adicionarImportadas(novas: List<Transacao>, aoSalvar: () -> Unit) = guardar(novas, aoSalvar)

    private fun guardar(novas: List<Transacao>, aoSalvar: () -> Unit) {
        viewModelScope.launch {
            val mes = novas.maxOfOrNull { it.data }?.mesDoAno
            atualizar(antes = { repositorio.adicionar(novas) }) {
                mes?.let { m -> _estado.update { it.copy(mes = m) } }
                aoSalvar()
            }
        }
    }

    // Executa [antes], relê a lista e publica o resultado. Qualquer falha do repositório vira a tela de erro.
    private suspend fun atualizar(antes: suspend () -> Unit = {}, depois: () -> Unit) {
        try {
            antes()
            val lista = repositorio.listar()
            _estado.update { it.copy(tela = if (lista.isEmpty()) EstadoTela.Vazio else EstadoTela.Sucesso(lista)) }
            depois()
        } catch (e: FalhaNoRepositorio) {
            _estado.update { it.copy(tela = EstadoTela.Erro(mensagemDoErro(e))) }
        }
    }

    private fun mensagemDoErro(falha: FalhaNoRepositorio): String = when (falha) {
        is FalhaNoRepositorio.SemConexao -> "Sem conexão com o servidor. Confira a rede e tente de novo."
        is FalhaNoRepositorio.RespostaInvalida -> "O servidor respondeu algo inesperado (${falha.message})."
    }
}
