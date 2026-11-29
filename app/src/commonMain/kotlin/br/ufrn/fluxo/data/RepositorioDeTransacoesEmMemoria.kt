package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao

/**
 * Guarda as transações só enquanto o app está aberto. O app de produção usa a api; este serve aos testes e
 * aos previews, que passam [iniciais]. Como a api, dá um id novo a cada transação que entra, então duas nunca
 * dividem o mesmo id (e a mesma chave na lista da tela), venha o id de onde vier.
 */
class RepositorioDeTransacoesEmMemoria(iniciais: List<Transacao> = emptyList()) : RepositorioDeTransacoes {
    private var transacoes = iniciais
    private var proximoId = 1

    override suspend fun listar(): Listagem = Listagem(transacoes)

    override suspend fun adicionar(novas: List<Transacao>) {
        transacoes = transacoes + novas.map { it.copy(id = "mem-${proximoId++}") }
    }
}
