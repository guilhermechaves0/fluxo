package br.ufrn.fluxo.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import br.ufrn.fluxo.dominio.Transacao
import kotlinx.coroutines.flow.first
import kotlinx.io.IOException
import kotlinx.serialization.builtins.ListSerializer
import okio.Path.Companion.toPath

// Escolhi o DataStore porque o que o app guarda é uma lista só, a última recebida, e não há o que consultar
// por campo: um banco (Room, SQLDelight) seria peso demais. A justificativa completa está em docs/arquitetura.md.
private val CHAVE_DA_LISTA = stringPreferencesKey("ultima_lista")
private val CHAVE_DO_ENDERECO = stringPreferencesKey("endereco_da_lista")
internal const val NOME_DO_ARQUIVO = "transacoes.preferences_pb"

// Um DataStore por arquivo e por processo: abrir dois no mesmo arquivo é erro. Se o Compose recriar o
// Koin (a Activity do Android recriada, por exemplo), o mesmo DataStore é reaproveitado. Quem chama é o
// `single` do Koin, que já cria um de cada vez.
private val armazens = mutableMapOf<String, DataStore<Preferences>>()

/** O DataStore do arquivo `transacoes.preferences_pb` em [pasta], que cada plataforma informa. */
internal fun criarDataStore(pasta: String): DataStore<Preferences> = armazens.getOrPut(pasta) {
    // Um arquivo corrompido é trocado por um vazio: sem isso, toda leitura e toda gravação falhariam para sempre.
    PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { "$pasta/$NOME_DO_ARQUIVO".toPath() },
    )
}

/**
 * A última lista de transações recebida da api, num arquivo do aparelho. Sobrevive ao fechamento do app.
 * Grava o JSON no mesmo formato da api ([TransacaoDto]), numa chave de texto, junto com o [endereco] da api de
 * onde a lista veio: uma lista de outro servidor não vale como cache deste.
 */
class CacheDeTransacoes internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val endereco: String,
) {
    constructor(pasta: String, endereco: String) : this(criarDataStore(pasta), endereco)

    private val serializador = ListSerializer(TransacaoDto.serializer())

    suspend fun salvar(transacoes: List<Transacao>) {
        val json = JsonDaApi.encodeToString(serializador, transacoes.map { it.paraDto() })
        dataStore.edit {
            it[CHAVE_DA_LISTA] = json
            it[CHAVE_DO_ENDERECO] = endereco
        }
    }

    /**
     * A última lista guardada, ou `null` se nunca se guardou nada, se ela veio de outro endereço da api ou se o
     * arquivo não se lê mais.
     */
    suspend fun ler(): List<Transacao>? = try {
        val guardado = dataStore.data.first()
        val json = guardado[CHAVE_DA_LISTA]?.takeIf { guardado[CHAVE_DO_ENDERECO] == endereco }
        json?.let { JsonDaApi.decodeFromString(serializador, it).map { dto -> dto.paraDominio() } }
    } catch (_: IOException) {
        null // o arquivo não abre: é como se não houvesse cache
    } catch (_: IllegalArgumentException) {
        null // arquivo de uma versão antiga ou corrompido: idem
    }
}
