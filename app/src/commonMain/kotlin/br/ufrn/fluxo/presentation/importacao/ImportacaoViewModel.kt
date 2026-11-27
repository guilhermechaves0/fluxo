package br.ufrn.fluxo.presentation.importacao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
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

    fun importar(arquivo: ArquivoEscolhido) {
        _estado.value = EstadoDaImportacao.Lendo(arquivo.nome)
        viewModelScope.launch {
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
        _estado.value = EstadoDaImportacao.Inicial
    }
}
