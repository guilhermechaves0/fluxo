package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import br.ufrn.fluxo.dubles.apagarPastasDeTeste
import br.ufrn.fluxo.dubles.pastaDeTeste
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private const val ENDERECO = "http://api"

// O cache com o DataStore de verdade, num arquivo da pasta temporária, e o remoto no lugar de um dublê.
class RepositorioDeTransacoesComCacheTest {
    private val pasta = pastaDeTeste()
    private val cache = CacheDeTransacoes(pasta, ENDERECO)
    private val remoto = RepositorioDeTransacoesFalso(transacoesDeExemplo)
    private val repositorio = RepositorioDeTransacoesComCache(remoto, cache)

    @AfterTest
    fun apagarPastas() = apagarPastasDeTeste()

    @Test
    fun comConexaoDevolveAListaEGuardaNoAparelho() = runTest {
        val listagem = repositorio.listar()
        assertEquals(transacoesDeExemplo, listagem.transacoes)
        assertEquals(false, listagem.desatualizada)
        assertEquals(transacoesDeExemplo, cache.ler())
    }

    @Test
    fun semConexaoDevolveAUltimaListaMarcadaComoDesatualizada() = runTest {
        repositorio.listar()
        remoto.falha = FalhaNoRepositorio.SemConexao()
        val listagem = repositorio.listar()
        assertEquals(transacoesDeExemplo, listagem.transacoes)
        assertEquals(true, listagem.desatualizada)
    }

    @Test
    fun semConexaoESemNadaGuardadoAFalhaContinua() = runTest {
        remoto.falha = FalhaNoRepositorio.SemConexao()
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio.listar() }
        assertNull(cache.ler())
    }

    @Test
    fun respostaInvalidaNaoCaiNoCacheEContinuaSendoErro() = runTest {
        repositorio.listar()
        remoto.falha = FalhaNoRepositorio.RespostaInvalida("status 500")
        assertFailsWith<FalhaNoRepositorio.RespostaInvalida> { repositorio.listar() }
    }

    @Test
    fun cadaRespostaDoServidorSubstituiOQueEstavaGuardado() = runTest {
        repositorio.listar()
        remoto.guardadas = transacoesDeExemplo.take(2)
        repositorio.listar()
        assertEquals(2, cache.ler()?.size)
    }

    @Test
    fun lancarSemConexaoNaoGuardaNemEnfileira() = runTest {
        repositorio.listar()
        remoto.falha = FalhaNoRepositorio.SemConexao()
        assertFailsWith<FalhaNoRepositorio.SemConexao> { repositorio.adicionar(transacoesDeExemplo.take(1)) }
        assertEquals(transacoesDeExemplo, cache.ler())
    }

    @Test
    fun arquivoCorrompidoViraSemCacheEVoltaAFuncionar() = runTest {
        val arquivo = Path(pasta, NOME_DO_ARQUIVO)
        SystemFileSystem.sink(arquivo).buffered().use { it.write(ByteArray(64) { b -> (b * 7 + 1).toByte() }) }
        assertNull(cache.ler())
        cache.salvar(transacoesDeExemplo)
        assertEquals(transacoesDeExemplo, cache.ler())
    }

    @Test
    fun listaDeOutroEnderecoDaApiNaoServeDeCache() = runTest {
        repositorio.listar()
        val deOutroServidor = CacheDeTransacoes(pasta, "http://outra-api")
        assertNull(deOutroServidor.ler())
        // Sem conexão com o novo endereço, a lista do servidor anterior não aparece como desatualizada.
        remoto.falha = FalhaNoRepositorio.SemConexao()
        val comOutroEndereco = RepositorioDeTransacoesComCache(remoto, deOutroServidor)
        assertFailsWith<FalhaNoRepositorio.SemConexao> { comOutroEndereco.listar() }
        // Voltando ao endereço de antes, a lista guardada continua valendo.
        assertEquals(transacoesDeExemplo, cache.ler())
    }
}
