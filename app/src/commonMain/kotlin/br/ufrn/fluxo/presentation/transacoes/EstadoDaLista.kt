package br.ufrn.fluxo.presentation.transacoes

import br.ufrn.fluxo.dominio.Mes
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.datetime.LocalDate

/**
 * Os estados possíveis da lista, como uma classe selada: o compilador conhece todos os casos, e um
 * `when` que esquecesse um deles não compilaria.
 */
sealed interface EstadoTela {
    data object Carregando : EstadoTela

    /** Nenhuma transação ainda, em mês nenhum. */
    data object Vazio : EstadoTela

    data class Sucesso(val transacoes: List<Transacao>) : EstadoTela

    data class Erro(val mensagem: String) : EstadoTela
}

/** Quem pediu a gravação que terminou: a navegação fecha só a tela dessa origem. */
enum class OrigemDoSalvo { FORMULARIO, IMPORTACAO }

/**
 * Tudo o que a tela da lista desenha: o conteúdo ([tela]), o mês mostrado e os filtros. [desatualizada] vale
 * quando a lista é a última guardada no aparelho, porque o servidor não respondeu. [aviso] é uma falha que
 * não derruba a tela, como a de salvar um lançamento: os dados continuam e a mensagem aparece por cima.
 * [salvando] vale enquanto um lançamento está sendo gravado (o botão Salvar fica desabilitado) e [salvo] é o
 * sinal de que a gravação terminou, com a origem dela: a navegação o consome para fechar o formulário ou a
 * importação. [gravacaoParcial] vale quando a gravação de uma importação falhou no meio: algumas transações podem
 * ter entrado na api, e a importação precisa recomeçar para reler a lista.
 */
data class EstadoDaLista(
    val tela: EstadoTela,
    val mes: Mes,
    val hoje: LocalDate,
    val filtro: FiltroTransacoes = FiltroTransacoes.TODAS,
    val categoria: String? = null,
    val desatualizada: Boolean = false,
    val aviso: String? = null,
    val salvando: Boolean = false,
    val salvo: OrigemDoSalvo? = null,
    val gravacaoParcial: Boolean = false,
) {
    /** As transações carregadas, ou nenhuma enquanto a lista carrega, está vazia ou falhou. */
    val transacoes: List<Transacao> get() = (tela as? EstadoTela.Sucesso)?.transacoes.orEmpty()

    /** O que a tela do mês mostra, calculado aqui e não na tela. */
    val visao: VisaoDoMes get() = VisaoDoMes.de(transacoes, mes, filtro, categoria)
}
