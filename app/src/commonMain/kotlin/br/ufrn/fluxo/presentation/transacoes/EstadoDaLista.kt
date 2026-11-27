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

/**
 * Tudo o que a tela da lista desenha: o conteúdo ([tela]), o mês mostrado e os filtros. [desatualizada] vale
 * quando a lista é a última guardada no aparelho, porque o servidor não respondeu. [aviso] é uma falha que
 * não derruba a tela, como a de salvar um lançamento: os dados continuam e a mensagem aparece por cima.
 */
data class EstadoDaLista(
    val tela: EstadoTela,
    val mes: Mes,
    val hoje: LocalDate,
    val filtro: FiltroTransacoes = FiltroTransacoes.TODAS,
    val categoria: String? = null,
    val desatualizada: Boolean = false,
    val aviso: String? = null,
) {
    /** As transações carregadas, ou nenhuma enquanto a lista carrega, está vazia ou falhou. */
    val transacoes: List<Transacao> get() = (tela as? EstadoTela.Sucesso)?.transacoes.orEmpty()
}
