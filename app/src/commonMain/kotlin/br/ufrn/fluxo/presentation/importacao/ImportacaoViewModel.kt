package br.ufrn.fluxo.presentation.importacao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Passo da importação de extrato. Monta a prévia comparando o extrato com as transações que já existem;
 * nada é gravado aqui, a confirmação é de quem guarda a lista.
 */
class ImportacaoViewModel(
    private val importacao: RepositorioDeImportacao,
    private val transacoes: RepositorioDeTransacoes,
) : ViewModel() {
    private val _estado = MutableStateFlow<EstadoDaImportacao>(EstadoDaImportacao.Inicial)
    val estado: StateFlow<EstadoDaImportacao> = _estado.asStateFlow()

    // Uma leitura nova (ou o reiniciar) cancela a anterior: uma prévia velha não aparece por cima do estado atual.
    private var leitura: Job? = null

    fun importar(arquivo: ArquivoEscolhido) {
        leitura?.cancel()
        _estado.value = EstadoDaImportacao.Lendo(arquivo.nome)
        leitura = viewModelScope.launch {
            _estado.value =
                try {
                    val extrato = importacao.previa(arquivo.nome, arquivo.conteudo)
                    montarPrevia(arquivo.nome, extrato, transacoes.listar().transacoes)
                } catch (e: FalhaNoRepositorio) {
                    EstadoDaImportacao.Falha(e.message ?: "Não consegui ler o extrato.")
                }
        }
    }

    /** Volta ao passo de escolher o arquivo, ao abrir a tela ou depois de confirmar. */
    fun reiniciar() {
        leitura?.cancel()
        _estado.value = EstadoDaImportacao.Inicial
    }
}
