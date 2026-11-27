package br.ufrn.fluxo.presentation.importacao

import br.ufrn.fluxo.domain.Extrato
import br.ufrn.fluxo.dominio.Transacao

/** Em que passo a importação está. A tela desenha cada passo e não guarda estado. */
sealed interface EstadoDaImportacao {
    data object Inicial : EstadoDaImportacao

    data class Lendo(val nomeDoArquivo: String) : EstadoDaImportacao

    /**
     * [novas] entram na lista ao confirmar; [repetidas] já estavam nela, de uma importação anterior;
     * [ignoradas] traz o motivo de cada linha do arquivo que não virou lançamento.
     */
    data class Previa(
        val nomeDoArquivo: String,
        val origem: String,
        val novas: List<Transacao>,
        val repetidas: Int,
        val ignoradas: List<String>,
    ) : EstadoDaImportacao

    data class Falha(val mensagem: String) : EstadoDaImportacao
}

/**
 * Separa o que é novo do que já está na lista. O id não serve para comparar: quem guarda as transações dá um id
 * novo a cada uma. Compara descrição (sem os espaços das pontas,
 * como a api a grava), valor, data e tipo, e cada transação que já existe cobre uma só do
 * extrato, para que dois cafés iguais no mesmo dia não virem um.
 */
fun montarPrevia(nomeDoArquivo: String, extrato: Extrato, existentes: List<Transacao>): EstadoDaImportacao.Previa {
    val restantes = existentes.groupingBy { it.semId() }.eachCount().toMutableMap()
    val (repetidas, novas) = extrato.transacoes.partition { transacao ->
        val chave = transacao.semId()
        val sobra = restantes[chave] ?: 0
        if (sobra > 0) restantes[chave] = sobra - 1
        sobra > 0
    }
    return EstadoDaImportacao.Previa(
        nomeDoArquivo = nomeDoArquivo,
        origem = extrato.origem,
        novas = novas.sortedByDescending { it.data },
        repetidas = repetidas.size,
        ignoradas = extrato.ignorados,
    )
}

private fun Transacao.semId() = copy(id = "", descricao = descricao.trim(), categoria = null)
