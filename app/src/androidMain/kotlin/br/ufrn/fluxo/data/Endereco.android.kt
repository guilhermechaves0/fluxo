package br.ufrn.fluxo.data

// Para trocar o endereço no celular, mude só esta linha. Com `adb reverse tcp:8081 tcp:8081` o localhost do
// aparelho é a api do computador; no emulador use "http://10.0.2.2:8081".
actual val enderecoDaApi: String = ENDERECO_LOCAL_DA_API
