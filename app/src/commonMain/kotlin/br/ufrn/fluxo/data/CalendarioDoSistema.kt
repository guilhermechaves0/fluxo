package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.Calendario
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** O dia de hoje pelo relógio e pelo fuso do aparelho. */
class CalendarioDoSistema : Calendario {
    override fun hoje(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())
}
