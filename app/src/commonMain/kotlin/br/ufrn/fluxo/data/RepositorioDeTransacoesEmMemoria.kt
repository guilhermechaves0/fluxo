package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao

/** Guarda as transações só enquanto o app está aberto. O app começa vazio; os testes passam [iniciais]. */
class RepositorioDeTransacoesEmMemoria(iniciais: List<Transacao> = emptyList()) : RepositorioDeTransacoes {
    private var transacoes = iniciais

    override suspend fun listar(): Listagem = Listagem(transacoes)

    override suspend fun adicionar(novas: List<Transacao>) {
        transacoes = transacoes + novas
    }
}
