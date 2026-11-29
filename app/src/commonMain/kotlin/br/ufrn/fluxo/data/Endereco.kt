package br.ufrn.fluxo.data

/**
 * Endereço da api do Fluxo (DIM0547), definido num lugar só e por plataforma. Sem barra no fim.
 *
 * - Desktop: a propriedade `-Dfluxo.api=...` ou a variável de ambiente `FLUXO_API` trocam o endereço sem
 *   mexer no código (`FLUXO_API=http://localhost:8083 mise x -- ./gradlew :app:run`). Sem nenhuma das duas,
 *   vale `http://localhost:8081`.
 * - Android: a constante de `Endereco.android.kt`. O padrão é `http://localhost:8081`, que chega à api do
 *   computador com `adb reverse tcp:8081 tcp:8081`. No emulador, troque por `http://10.0.2.2:8081`.
 *
 * HTTP sem TLS só passa no Android para `localhost`, `127.0.0.1` e `10.0.2.2` (seguranca_de_rede.xml). Uma
 * URL pública precisa ser `https://`.
 */
expect val enderecoDaApi: String

/** A porta que a api usa no desenvolvimento. A 8081 evita a 8080, que costuma estar ocupada. */
const val ENDERECO_LOCAL_DA_API = "http://localhost:8081"
