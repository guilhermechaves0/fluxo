package br.ufrn.fluxo

import br.ufrn.fluxo.domain.Calendario
import br.ufrn.fluxo.domain.RepositorioDeImportacao
import br.ufrn.fluxo.domain.RepositorioDeTransacoes
import org.koin.test.verify.verify
import kotlin.test.Test

// verify() lê os construtores e acusa dependência sem definição, sem criar nenhum objeto. Só existe na JVM.
class ModulosVerificadosTest {
    @Test
    fun cadaConstrutorDeViewModelTemSuasDependenciasDefinidas() {
        moduloDeViewModels.verify(
            extraTypes = listOf(RepositorioDeTransacoes::class, RepositorioDeImportacao::class, Calendario::class),
        )
    }
}
