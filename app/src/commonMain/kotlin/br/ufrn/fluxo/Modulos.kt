package br.ufrn.fluxo

import br.ufrn.fluxo.data.ApiDoFluxo
import br.ufrn.fluxo.data.CalendarioDoSistema
import br.ufrn.fluxo.data.RepositorioDeTransacoesEmMemoria
import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import br.ufrn.fluxo.presentation.importacao.ImportacaoViewModel
import br.ufrn.fluxo.presentation.lancamento.LancamentoViewModel
import br.ufrn.fluxo.presentation.transacoes.TransacoesViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

// A raiz de composição: o único lugar que conhece as três camadas e as liga. Trocar a implementação
// de um repositório (memória, rede, banco local) é trocar uma linha em [moduloDeDados].

/** Os repositórios e o relógio. Os testes de interface põem os seus dublês no lugar deste módulo. */
val moduloDeDados = module {
    single<RepositorioDeTransacoes> { RepositorioDeTransacoesEmMemoria() }
    single<RepositorioDeImportacao> { ApiDoFluxo() }
    single<Calendario> { CalendarioDoSistema() }
}

/** Os ViewModels; o Koin entrega aos construtores os repositórios de [moduloDeDados]. */
val moduloDeViewModels = module {
    viewModelOf(::TransacoesViewModel)
    viewModelOf(::ImportacaoViewModel)
    viewModelOf(::LancamentoViewModel)
}

val modulosDoFluxo = listOf(moduloDeDados, moduloDeViewModels)
