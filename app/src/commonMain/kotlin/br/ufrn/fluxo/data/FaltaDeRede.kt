package br.ufrn.fluxo.data

/**
 * Verdadeiro para as exceções de rede que o Ktor não lança como `IOException`. O motor CIO do desktop lança
 * `UnresolvedAddressException` quando o nome do servidor não resolve, e ela é uma `IllegalArgumentException`:
 * sem esta conferência, cairia em "resposta inválida" e o cache não entraria. Fica por plataforma porque a
 * classe é do Java.
 */
internal expect fun Throwable.indicaFaltaDeRede(): Boolean
