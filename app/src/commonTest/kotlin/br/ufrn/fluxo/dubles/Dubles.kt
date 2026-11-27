package br.ufrn.fluxo.dubles

import br.ufrn.fluxo.domain.Extrato
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val DEMORA_DA_REDE = 500.milliseconds

/**
 * Dublê do repositório de transações: responde o que o teste mandar depois de [demora] de "rede". Com
 * `runTest` o tempo é virtual, então o teste não espera de verdade. [falha] faz toda chamada falhar.
 */
class RepositorioDeTransacoesFalso(
    var guardadas: List<Transacao> = emptyList(),
    var falha: FalhaNoRepositorio? = null,
    private val demora: Duration = DEMORA_DA_REDE,
) : RepositorioDeTransacoes {
    var chamadasDeListar = 0
        private set

    override suspend fun listar(): List<Transacao> {
        delay(demora)
        chamadasDeListar++
        falha?.let { throw it }
        return guardadas
    }

    override suspend fun adicionar(novas: List<Transacao>) {
        delay(demora)
        falha?.let { throw it }
        guardadas = guardadas + novas
    }
}

/** Dublê da importação para os testes que não importam nada: qualquer chamada é erro do teste. */
object ImportacaoSemUso : RepositorioDeImportacao {
    override suspend fun previa(nomeDoArquivo: String, conteudo: ByteArray): Extrato =
        error("Este teste não deveria importar.")
}
