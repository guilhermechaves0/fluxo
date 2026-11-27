package br.ufrn.fluxo.domain

import br.ufrn.fluxo.dominio.Transacao
import kotlinx.datetime.LocalDate

// O que o app precisa de fora dele, como interfaces. As telas e os ViewModels conhecem só estas
// interfaces; quem as implementa (memória, rede, banco local) é escolhido na hora de montar o app.
// Todas as falhas saem como [FalhaNoRepositorio].

/** De onde vêm as transações e para onde vão as novas. */
interface RepositorioDeTransacoes {
    suspend fun listar(): List<Transacao>

    suspend fun adicionar(novas: List<Transacao>)
}

/** O que a importação entendeu de um extrato. [ignorados] traz o motivo de cada linha que ficou de fora. */
data class Extrato(val origem: String, val transacoes: List<Transacao>, val ignorados: List<String>)

/** Transforma o arquivo de um extrato em transações, sem gravar nada. */
interface RepositorioDeImportacao {
    suspend fun previa(nomeDoArquivo: String, conteudo: ByteArray): Extrato
}

/** O dia de hoje, separado do relógio do sistema para que os testes fixem a data. */
fun interface Calendario {
    fun hoje(): LocalDate
}
