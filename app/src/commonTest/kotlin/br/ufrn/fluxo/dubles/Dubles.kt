package br.ufrn.fluxo.dubles

import br.ufrn.fluxo.domain.Extrato
import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.domain.Listagem
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.coroutines.delay
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val DEMORA_DA_REDE = 500.milliseconds

/**
 * Dublê do repositório de transações: responde o que o teste mandar depois de [demora] de "rede". Com
 * `runTest` o tempo é virtual, então o teste não espera de verdade. [falha] faz toda chamada falhar e
 * [desatualizada] marca a lista como a guardada no aparelho.
 */
class RepositorioDeTransacoesFalso(
    var guardadas: List<Transacao> = emptyList(),
    var falha: FalhaNoRepositorio? = null,
    var desatualizada: Boolean = false,
    private val demora: Duration = DEMORA_DA_REDE,
) : RepositorioDeTransacoes {
    var chamadasDeListar = 0
        private set

    override suspend fun listar(): Listagem {
        delay(demora)
        chamadasDeListar++
        falha?.let { throw it }
        return Listagem(guardadas, desatualizada)
    }

    override suspend fun adicionar(novas: List<Transacao>) {
        delay(demora)
        falha?.let { throw it }
        // Como a api, dá um id novo a cada transação que entra.
        guardadas = guardadas + novas.mapIndexed { i, nova -> nova.copy(id = "falso-${guardadas.size + i + 1}") }
    }
}

/** Dublê da importação para os testes que não importam nada: qualquer chamada é erro do teste. */
object ImportacaoSemUso : RepositorioDeImportacao {
    override suspend fun previa(nomeDoArquivo: String, conteudo: ByteArray): Extrato =
        error("Este teste não deveria importar.")
}

private val pastasCriadas = mutableListOf<Path>()

/** Uma pasta nova e vazia no diretório temporário, para o cache de um teste gravar o arquivo. */
fun pastaDeTeste(): String {
    val pasta = Path(SystemTemporaryDirectory, "fluxo-teste-${Random.nextLong().toULong()}")
    SystemFileSystem.createDirectories(pasta)
    pastasCriadas += pasta
    return pasta.toString()
}

/** Apaga as pastas que [pastaDeTeste] criou, com o que o DataStore gravou dentro. Chamar ao fim de cada teste. */
fun apagarPastasDeTeste() {
    pastasCriadas.forEach { pasta ->
        if (SystemFileSystem.exists(pasta)) {
            SystemFileSystem.list(pasta).forEach { SystemFileSystem.delete(it, mustExist = false) }
            SystemFileSystem.delete(pasta, mustExist = false)
        }
    }
    pastasCriadas.clear()
}
