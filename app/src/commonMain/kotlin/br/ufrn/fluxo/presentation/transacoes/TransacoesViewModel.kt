package br.ufrn.fluxo.presentation.transacoes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.Listagem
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
        _estado.update { it.copy(tela = EstadoTela.Carregando, aviso = null) }
        viewModelScope.launch {
            try {
                publicar(repositorio.listar())
            } catch (e: FalhaNoRepositorio) {
                _estado.update { it.copy(tela = EstadoTela.Erro(mensagemDoErro(e))) }
            }
        }
    }

    /** Fecha o aviso de falha que está por cima da tela. */
    fun dispensarAviso() = _estado.update { it.copy(aviso = null) }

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
        _estado.update { it.copy(aviso = null) }
        viewModelScope.launch {
            try {
                repositorio.adicionar(novas)
            } catch (e: FalhaNoRepositorio) {
                // Não salvou: a lista e o formulário ficam como estão, e só um aviso aparece.
                _estado.update { it.copy(aviso = avisoDeSalvar(e)) }
                return@launch
            }
            try {
                publicar(repositorio.listar())
            } catch (e: FalhaNoRepositorio) {
                _estado.update { it.copy(aviso = "Salvei, mas não consegui atualizar a lista. ${mensagemDoErro(e)}") }
            }
            novas.maxOfOrNull { it.data }?.mesDoAno?.let { mes -> _estado.update { it.copy(mes = mes) } }
            aoSalvar()
        }
    }

    // Publica a lista que o repositório devolveu e se ela é a guardada no aparelho.
    private fun publicar(listagem: Listagem) = _estado.update {
        val tela = if (listagem.transacoes.isEmpty()) EstadoTela.Vazio else EstadoTela.Sucesso(listagem.transacoes)
        it.copy(tela = tela, desatualizada = listagem.desatualizada)
    }

    private fun mensagemDoErro(falha: FalhaNoRepositorio): String = when (falha) {
        is FalhaNoRepositorio.SemConexao -> "Sem conexão com o servidor. Confira a rede e tente de novo."
        is FalhaNoRepositorio.RespostaInvalida -> "O servidor respondeu algo inesperado (${falha.message})."
    }

    private fun avisoDeSalvar(falha: FalhaNoRepositorio): String = when (falha) {
        is FalhaNoRepositorio.SemConexao -> "Sem conexão: não consegui salvar. Seus dados continuam aqui."
        is FalhaNoRepositorio.RespostaInvalida -> "O servidor não aceitou o lançamento (${falha.message})."
    }
}
