package br.ufrn.fluxo.data

import br.ufrn.fluxo.domain.FalhaNoRepositorio
import br.ufrn.fluxo.dubles.RepositorioDeTransacoesFalso
import br.ufrn.fluxo.dubles.pastaDeTeste
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

// O cache com o DataStore de verdade, num arquivo da pasta temporária, e o remoto no lugar de um dublê.
class RepositorioDeTransacoesComCacheTest {
    private val cache = CacheDeTransacoes(pastaDeTeste())
    private val remoto = RepositorioDeTransacoesFalso(transacoesDeExemplo)
    private val repositorio = RepositorioDeTransacoesComCache(remoto, cache)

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
}
