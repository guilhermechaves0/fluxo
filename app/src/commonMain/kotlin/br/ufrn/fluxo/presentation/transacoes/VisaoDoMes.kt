package br.ufrn.fluxo.presentation.transacoes

import br.ufrn.fluxo.dominio.Mes
import br.ufrn.fluxo.dominio.Tipo
import br.ufrn.fluxo.dominio.Transacao
import br.ufrn.fluxo.dominio.doMes
import br.ufrn.fluxo.dominio.porTipo

/**
 * O que a tela do mês mostra, já calculado: as transações [visiveis] depois dos filtros, as [fatias] de
 * gasto por categoria e os totais de [gasto] e [entrada], em centavos. O cálculo fica fora do `@Composable`
 * (vem de [EstadoDaLista.visao]) e a tela só desenha.
 */
data class VisaoDoMes(
    val visiveis: List<Transacao>,
    val fatias: List<FatiaDoMes>,
    val gasto: Long,
    val entrada: Long,
) {
    companion object {
        fun de(transacoes: List<Transacao>, mes: Mes, filtro: FiltroTransacoes, categoria: String?): VisaoDoMes {
            val doMes = transacoes.doMes(mes)
            return VisaoDoMes(
                visiveis = doMes.porTipo(filtro.tipo).daCategoria(categoria),
                fatias = doMes.fatiasDeGasto(),
                gasto = doMes.filter { it.tipo == Tipo.DESPESA }.sumOf { it.valorCentavos },
                entrada = doMes.filter { it.tipo == Tipo.RECEITA }.sumOf { it.valorCentavos },
            )
        }
    }
}
