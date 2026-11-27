package br.ufrn.fluxo.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.coroutines.flow.first
import kotlinx.io.IOException
import kotlinx.serialization.builtins.ListSerializer
import okio.Path.Companion.toPath

// Escolhi o DataStore porque o que o app guarda é uma lista só, a última recebida, e não há o que consultar
// por campo: um banco (Room, SQLDelight) seria peso demais. A justificativa completa está em docs/arquitetura.md.
private val CHAVE_DA_LISTA = stringPreferencesKey("ultima_lista")
private const val NOME_DO_ARQUIVO = "transacoes.preferences_pb"

// Um DataStore por arquivo e por processo: abrir dois no mesmo arquivo é erro. Se o Compose recriar o
// Koin (a Activity do Android recriada, por exemplo), o mesmo DataStore é reaproveitado. Quem chama é o
// `single` do Koin, que já cria um de cada vez.
private val armazens = mutableMapOf<String, DataStore<Preferences>>()

/** O DataStore do arquivo `transacoes.preferences_pb` em [pasta], que cada plataforma informa. */
internal fun criarDataStore(pasta: String): DataStore<Preferences> = armazens.getOrPut(pasta) {
    PreferenceDataStoreFactory.createWithPath(produceFile = { "$pasta/$NOME_DO_ARQUIVO".toPath() })
}

/**
 * A última lista de transações recebida da api, num arquivo do aparelho. Sobrevive ao fechamento do app.
 * Grava o JSON no mesmo formato da api ([TransacaoDto]), numa só chave de texto.
 */
class CacheDeTransacoes internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(pasta: String) : this(criarDataStore(pasta))

    private val serializador = ListSerializer(TransacaoDto.serializer())

    suspend fun salvar(transacoes: List<Transacao>) {
        val json = JsonDaApi.encodeToString(serializador, transacoes.map { it.paraDto() })
        dataStore.edit { it[CHAVE_DA_LISTA] = json }
    }

    /** A última lista guardada, ou `null` se nunca se guardou nada (ou se o arquivo não se lê mais). */
    suspend fun ler(): List<Transacao>? {
        return try {
            val json = dataStore.data.first()[CHAVE_DA_LISTA] ?: return null
            JsonDaApi.decodeFromString(serializador, json).map { it.paraDominio() }
        } catch (_: IOException) {
            null // o arquivo não abre: é como se não houvesse cache
        } catch (_: IllegalArgumentException) {
            null // arquivo de uma versão antiga ou corrompido: idem
        }
    }
}
