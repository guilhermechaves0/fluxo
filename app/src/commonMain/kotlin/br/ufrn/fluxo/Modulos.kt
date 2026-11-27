package br.ufrn.fluxo

import br.ufrn.fluxo.data.ApiDoFluxo
import br.ufrn.fluxo.data.CacheDeTransacoes
import br.ufrn.fluxo.data.CalendarioDoSistema
import br.ufrn.fluxo.data.RepositorioDeTransacoesComCache
import br.ufrn.fluxo.data.RepositorioDeTransacoesRemoto
import br.ufrn.fluxo.data.criarClienteHttp
import br.ufrn.fluxo.data.enderecoDaApi
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

// A raiz de composição: o único lugar que conhece as três camadas e as liga. Trocar a implementação
// de um repositório (memória, rede, cache local) é trocar uma linha em [moduloDeDados].

/**
 * Os repositórios e o relógio. [pastaDeDados] é onde o cache pode gravar arquivos, e cada plataforma sabe
 * qual é (no Android, a `filesDir` do contexto; no desktop, uma pasta do usuário). Os testes de interface
 * põem os seus dublês no lugar deste módulo.
 */
fun moduloDeDados(pastaDeDados: String) = module {
    single { criarClienteHttp() }
    single { CacheDeTransacoes(pastaDeDados, enderecoDaApi) }
    single<RepositorioDeTransacoes> {
        RepositorioDeTransacoesComCache(RepositorioDeTransacoesRemoto(get(), enderecoDaApi), get())
    }
    single<RepositorioDeImportacao> { ApiDoFluxo(enderecoDaApi) }
    single<Calendario> { CalendarioDoSistema() }
}

/** Os ViewModels; o Koin entrega aos construtores os repositórios de [moduloDeDados]. */
val moduloDeViewModels = module {
    viewModelOf(::TransacoesViewModel)
    viewModelOf(::ImportacaoViewModel)
    viewModelOf(::LancamentoViewModel)
}

fun modulosDoFluxo(pastaDeDados: String) = listOf(moduloDeDados(pastaDeDados), moduloDeViewModels)
