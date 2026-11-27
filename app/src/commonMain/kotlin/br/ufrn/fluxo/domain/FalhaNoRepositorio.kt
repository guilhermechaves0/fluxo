package br.ufrn.fluxo.domain

/**
 * Por que um repositório não entregou o que se pediu. Cada caso vira uma mensagem diferente na tela.
 * A `message` de cada falha já pode ir para o usuário.
 */
sealed class FalhaNoRepositorio(mensagem: String, causa: Throwable?) : Exception(mensagem, causa) {
    /** A rede ou o servidor não respondeu. */
    class SemConexao(mensagem: String = "Sem conexão com o servidor.", causa: Throwable? = null) :
        FalhaNoRepositorio(mensagem, causa)

    /** O servidor respondeu, mas com algo que o app não aceita: erro da api ou corpo fora do formato. */
    class RespostaInvalida(mensagem: String = "O servidor respondeu algo inesperado.", causa: Throwable? = null) :
        FalhaNoRepositorio(mensagem, causa)
}
