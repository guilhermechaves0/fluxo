package br.ufrn.fluxo.data

import java.nio.channels.UnresolvedAddressException

internal actual fun Throwable.indicaFaltaDeRede(): Boolean = this is UnresolvedAddressException
