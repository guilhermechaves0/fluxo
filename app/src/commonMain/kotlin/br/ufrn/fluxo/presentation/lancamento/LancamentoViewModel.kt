package br.ufrn.fluxo.presentation.lancamento

import androidx.lifecycle.ViewModel
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.dominio.formatarData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * O que está digitado no formulário de lançamento. Guardar aqui, e não na tela, mantém o texto quando
 * a janela gira. Salvar é com [br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel].
 */
class LancamentoViewModel(calendario: Calendario) : ViewModel() {
    private val _rascunho = MutableStateFlow(RascunhoTransacao(data = formatarData(calendario.hoje())))
    val rascunho: StateFlow<RascunhoTransacao> = _rascunho.asStateFlow()

    fun mudar(novo: RascunhoTransacao) {
        _rascunho.value = novo
    }
}
