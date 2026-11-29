package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.io.IOException

/**
 * Um repositório que usa outro: pede a lista ao [remoto] e guarda o que veio. Sem conexão, devolve a
 * última lista guardada, marcada como desatualizada; sem nada guardado, a falha continua. O ViewModel não
 * sabe que existe cache: só vê [Listagem.desatualizada]. Só a falta de conexão cai no cache; uma resposta
 * inválida do servidor é erro de verdade e aparece como tal.
 */
class RepositorioDeTransacoesComCache(
    private val remoto: RepositorioDeTransacoes,
    private val cache: CacheDeTransacoes,
) : RepositorioDeTransacoes {
    override suspend fun listar(): Listagem = try {
        remoto.listar().also { guardar(it.transacoes) }
    } catch (e: FalhaNoRepositorio.SemConexao) {
        val guardadas = cache.ler() ?: throw e
        Listagem(guardadas, desatualizada = true)
    }

    // Lançar sem conexão não entra numa fila: a falha sobe e a tela avisa que não deu para salvar.
    override suspend fun adicionar(novas: List<Transacao>) = remoto.adicionar(novas)

    // Guardar é um favor: se o disco falhar, a lista que veio do servidor continua valendo.
    private suspend fun guardar(transacoes: List<Transacao>) {
        try {
            cache.salvar(transacoes)
        } catch (_: IOException) {
            // sem cache nesta vez
        }
    }
}
