package br.ufrn.fluxo.data

// Propriedade, depois variável de ambiente, depois o endereço local.
actual val enderecoDaApi: String =
    (System.getProperty("fluxo.api") ?: System.getenv("FLUXO_API") ?: ENDERECO_LOCAL_DA_API).trimEnd('/')
