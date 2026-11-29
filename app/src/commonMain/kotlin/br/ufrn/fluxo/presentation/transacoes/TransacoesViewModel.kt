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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// O id de uma transação nova quem dá é o repositório (a api devolve o dela); este só ocupa o campo até lá.
private const val ID_PROVISORIO = "novo"

/**
 * Estado da lista do mês. Fica acima da navegação, então a lista, o detalhe, o formulário e a importação
 * enxergam as mesmas transações. O repositório chega pelo construtor.
 *
 * Cada operação roda no `viewModelScope`, que sobrevive à troca de Activity, e termina avisando pelo estado
 * (`salvo`, `aviso`), não por um callback que prenderia a tela que o chamou.
 */
class TransacoesViewModel(private val repositorio: RepositorioDeTransacoes, private val calendario: Calendario) :
    ViewModel() {
    private var cargaEmCurso: Job? = null

    // Só o ViewModel altera o estado; a tela enxerga um StateFlow.
    private val _estado =
        MutableStateFlow(calendario.hoje().let { EstadoDaLista(EstadoTela.Carregando, it.mesDoAno, it) })
    val estado: StateFlow<EstadoDaLista> = _estado.asStateFlow()

    init {
        carregar()
    }

    /**
     * Busca a lista no repositório, passando por Carregando. Também é o Tentar de novo da tela de erro. Uma
     * carga nova cancela a anterior, e durante uma gravação não faz nada: a gravação relê a lista no fim.
     */
    fun carregar() {
        if (_estado.value.salvando) return
        cargaEmCurso?.cancel()
        _estado.update { it.copy(tela = EstadoTela.Carregando, aviso = null) }
        cargaEmCurso = viewModelScope.launch {
            try {
                publicar(repositorio.listar())
            } catch (e: FalhaNoRepositorio) {
                _estado.update { it.copy(tela = EstadoTela.Erro(mensagemDoErro(e))) }
            }
        }
    }

    /** Fecha o aviso de falha que está por cima da tela. */
    fun dispensarAviso() = _estado.update { it.copy(aviso = null) }

    /** A navegação já tratou o `salvo` e a `gravacaoParcial`; os dois sinais voltam ao repouso. */
    fun consumirSalvo() = _estado.update { it.copy(salvo = null, gravacaoParcial = false) }

    fun trocarMes(mes: Mes) = _estado.update { it.copy(mes = mes, categoria = null) } // cada mês tem as suas categorias

    fun trocarFiltro(filtro: FiltroTransacoes) = _estado.update { it.copy(filtro = filtro) }

    fun trocarCategoria(categoria: String?) = _estado.update { it.copy(categoria = categoria) }

    /** Lança o que foi digitado no formulário e vai para o mês do lançamento. Sinaliza `salvo` se deu certo. */
    fun adicionar(rascunho: RascunhoTransacao) {
        rascunho.paraTransacao(id = ID_PROVISORIO)?.let { guardar(listOf(it), OrigemDoSalvo.FORMULARIO) }
    }

    /** Acrescenta as transações de uma importação confirmada e vai para o mês da mais recente. */
    fun adicionarImportadas(novas: List<Transacao>) = guardar(novas, OrigemDoSalvo.IMPORTACAO)

    // Um toque em Salvar enquanto outro está gravando não faz nada, então nada é gravado em dobro.
    private fun guardar(novas: List<Transacao>, origem: OrigemDoSalvo) {
        if (_estado.value.salvando) return
        cargaEmCurso?.cancel()
        _estado.update { it.copy(salvando = true, aviso = null) }
        viewModelScope.launch {
            try {
                salvar(novas, origem)
            } finally {
                _estado.update { it.copy(salvando = false) }
            }
            // Gravar cancela a carga em curso. Se era a inicial e a gravação (ou a releitura) falhou, ninguém
            // publicou outra tela e o spinner ficaria para sempre: carrega de novo, sem perder o aviso.
            if (_estado.value.tela == EstadoTela.Carregando) {
                val aviso = _estado.value.aviso
                carregar()
                _estado.update { it.copy(aviso = aviso) }
            }
        }
    }

    private suspend fun salvar(novas: List<Transacao>, origem: OrigemDoSalvo) {
        try {
            repositorio.adicionar(novas)
        } catch (e: FalhaNoRepositorio) {
            // Não salvou: a lista e o formulário ficam como estão, e só um aviso aparece. Na importação, que grava
            // uma transação por vez, algumas podem ter entrado: ela recomeça para reler a lista.
            val parcial = origem == OrigemDoSalvo.IMPORTACAO
            _estado.update {
                it.copy(aviso = if (parcial) avisoDeImportar(e) else avisoDeSalvar(e), gravacaoParcial = parcial)
            }
            return
        }
        try {
            publicar(repositorio.listar())
        } catch (e: FalhaNoRepositorio) {
            _estado.update { it.copy(aviso = "Salvei, mas não consegui atualizar a lista. ${mensagemDoErro(e)}") }
        }
        val mes = novas.maxOfOrNull { it.data }?.mesDoAno
        _estado.update { it.copy(mes = mes ?: it.mes, salvo = origem) }
    }

    // Publica a lista que o repositório devolveu e se ela é a guardada no aparelho. O "hoje" é lido de novo
    // a cada publicação: com o app aberto de um dia para o outro, "Hoje" e "Ontem" acompanham o relógio.
    private fun publicar(listagem: Listagem) = _estado.update {
        val tela = if (listagem.transacoes.isEmpty()) EstadoTela.Vazio else EstadoTela.Sucesso(listagem.transacoes)
        it.copy(tela = tela, desatualizada = listagem.desatualizada, hoje = calendario.hoje())
    }
}
