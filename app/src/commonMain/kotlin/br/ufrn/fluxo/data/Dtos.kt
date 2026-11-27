package br.ufrn.fluxo.data

import br.ufrn.fluxo.dominio.Tipo
import br.ufrn.fluxo.dominio.Transacao
import br.ufrn.fluxo.dominio.categoriaPeloNome
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

// Os formatos JSON da api, separados do domínio: se a api mudar um nome de campo, mudam o DTO e a conversão,
// e o resto do app continua igual. O domínio não conhece nada deste arquivo.

/** Uma transação como a api a devolve. É também o formato guardado no cache do aparelho. */
@Serializable
internal data class TransacaoDto(
    val id: String,
    val descricao: String,
    val valorCentavos: Long,
    val data: String,
    val tipo: String,
    val categoria: String? = null,
) {
    /** Data fora do formato, tipo desconhecido ou valor inválido saem como IllegalArgumentException. */
    fun paraDominio() = Transacao(
        id,
        descricao,
        valorCentavos,
        LocalDate.parse(data),
        Tipo.valueOf(tipo),
        categoria?.takeIf { it.isNotBlank() }?.let(::categoriaPeloNome),
    )
}

/** Corpo do POST de transação. O `id` não vai: quem atribui é a api. */
@Serializable
internal data class NovaTransacaoDto(
    val descricao: String,
    val valorCentavos: Long,
    val data: String,
    val tipo: String,
    val categoria: String? = null,
)

@Serializable
internal data class ContaDto(val id: String, val nome: String)

@Serializable
internal data class NovaContaDto(val nome: String)

/** Uma página de qualquer listagem da api. Os campos `pagina` e `tamanho` o app não usa. */
@Serializable
internal data class PaginaDto<T>(val itens: List<T>, val total: Long)

internal fun Transacao.paraNovoDto() = NovaTransacaoDto(
    descricao = descricao,
    valorCentavos = valorCentavos,
    data = data.toString(),
    tipo = tipo.name,
    categoria = categoria?.nome,
)

internal fun Transacao.paraDto() = TransacaoDto(
    id = id,
    descricao = descricao,
    valorCentavos = valorCentavos,
    data = data.toString(),
    tipo = tipo.name,
    categoria = categoria?.nome,
)
