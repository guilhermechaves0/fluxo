package br.ufrn.fluxo.presentation.transacoes

import br.ufrn.fluxo.domain.FalhaNoRepositorio

// Uma mensagem por falha. A `message` de [FalhaNoRepositorio.RespostaInvalida] já diz o que o servidor respondeu.

/** Quando a lista não chegou: vai para a tela de erro, com o botão de tentar de novo. */
internal fun mensagemDoErro(falha: FalhaNoRepositorio): String = when (falha) {
    is FalhaNoRepositorio.SemConexao -> "Sem conexão com o servidor. Confira a rede e tente de novo."
    is FalhaNoRepositorio.RespostaInvalida -> "O servidor respondeu algo inesperado (${falha.message})."
}

/** Quando o lançamento não foi gravado: vai para o aviso por cima da tela, que continua como estava. */
internal fun avisoDeSalvar(falha: FalhaNoRepositorio): String = when (falha) {
    is FalhaNoRepositorio.SemConexao -> "Sem conexão: não consegui salvar. Seus dados continuam aqui."
    is FalhaNoRepositorio.RespostaInvalida -> "O servidor não aceitou o lançamento (${falha.message})."
}

/** Quando a gravação de uma importação falhou no meio: o que já entrou ficou na api. */
internal fun avisoDeImportar(falha: FalhaNoRepositorio): String {
    val motivo = when (falha) {
        is FalhaNoRepositorio.SemConexao -> "Sem conexão com o servidor"
        is FalhaNoRepositorio.RespostaInvalida -> "O servidor não aceitou tudo (${falha.message})"
    }
    return "$motivo. Algumas transações podem ter sido gravadas: escolha o arquivo de novo para ver o que falta."
}
