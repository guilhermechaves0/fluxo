# Como rodar

## Pré-requisitos

- [mise](https://mise.jdx.dev), que instala as versões do JDK 21, do Go 1.27, do buf e do arch-go usadas no projeto
- SDK do Android com a plataforma 37 (`platforms;android-37.0`), instalado pelo Android Studio ou pelo
  `android-commandlinetools`
- Docker, para subir o banco, a api e o importador juntos e para os testes de integração da api
- Celular Android com depuração USB ativada ou um emulador

## Primeira execução

```bash
mise trust && mise install
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
mise run ci
```

O `local.properties` guarda o caminho do SDK na máquina e fica fora do repositório.

## Tarefas

| Comando | O que faz |
|---|---|
| `mise run build` | Compila a api, o app para desktop, o APK e o serviço Go |
| `mise run test` | Roda os testes das duas stacks. Os de integração da api sobem um PostgreSQL num container |
| `mise run lint` | Roda ktlint, detekt, gofmt, go vet, arch-go e buf lint |
| `mise run ci` | Roda lint, build e testes na mesma ordem do GitHub Actions |
| `mise run up` | Sobe o banco (porta 5432), a api (porta 8080) e o importador, que fala gRPC (porta 9090), com Docker Compose |
| `mise run gerar` | Gera de novo os stubs de Go do contrato, com `buf generate` |
| `mise run banco` | Sobe só o PostgreSQL do Docker Compose |
| `mise run run:api` | Sobe o banco e roda a api pelo Gradle, sem container |
| `mise run run:importador` | Roda o importador sem container |
| `mise run run:app` | Abre o app no desktop |
| `mise run run:android` | Instala e abre o app no celular conectado por USB |
| `mise run run:deeplink ID` | Abre no celular o detalhe da transação com esse id, pelo link `fluxo://transacao/ID`. O id é o que a api devolve |

## Só com o Docker

Numa máquina que só tem o Docker, sem mise, JDK nem SDK do Android, este comando constrói as duas imagens dentro
dos containers e sobe o banco, o importador e a api:

```bash
docker compose up --build
docker compose ps    # os três serviços aparecem como healthy
```

## O app e a api

O app busca os dados na api. O endereço padrão é `http://localhost:8081`, para não disputar a porta 8080 com outros
servidores da máquina. O jeito mais curto é subir a api nessa porta:

```bash
FLUXO_API_PORTA=8081 docker compose up --build -d --wait
mise run run:app
```

| Onde o app roda | Como apontar para a api |
|---|---|
| Desktop | A variável de ambiente `FLUXO_API` ou a propriedade `-Dfluxo.api` trocam o endereço: `FLUXO_API=http://localhost:8080 mise run run:app` |
| Celular por USB | `adb reverse tcp:8081 tcp:8081` faz o `localhost` do aparelho chegar à api do computador. Depois, `mise run run:android` |
| Emulador | Trocar a constante de `app/src/androidMain/kotlin/br/ufrn/fluxo/data/Endereco.android.kt` por `http://10.0.2.2:8081` |

O app usa uma conta só na api, chamada Principal, e a cria na primeira vez.

A última lista recebida fica guardada no aparelho. Para ver cada estado da tela:

| Estado | Como chegar nele |
|---|---|
| Lista vazia | Banco novo (`docker compose down -v` antes de subir) e o app aberto |
| Sucesso | Um lançamento pelo app ou um extrato importado |
| Sem rede, com a última lista | `docker compose stop fluxo-api` e o app aberto de novo. A faixa avisa que a lista pode estar desatualizada |
| Erro com Tentar de novo | A api parada e nada guardado: apagar `~/.fluxo/transacoes.preferences_pb` no desktop ou limpar os dados do app no Android |

## Banco de dados

A api grava no PostgreSQL 17. Ao subir, ela aplica as migrações de `api/src/main/resources/db/migration` com o
Flyway, então um banco vazio chega ao esquema atual sem nenhum passo manual. Os dados ficam no volume
`fluxo-db-dados`. Para começar do zero, use `docker compose down -v`.

Para aplicar só as migrações, sem subir o servidor, a api tem o subcomando `migrar`:

```bash
docker compose run --rm fluxo-api migrar
```

A api lê o endereço do banco de variáveis de ambiente. Os valores padrão são os do banco do Docker Compose:

| Variável | Padrão |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/fluxo` |
| `DB_USER` | `fluxo` |
| `DB_PASSWORD` | `fluxo` |
| `PORT` | `8080` |
| `FLUXO_IMPORTADOR_ENDERECO` | `localhost:9090` |

Se uma porta já estiver ocupada na máquina, dá para trocar só a porta do host no Docker Compose:

```bash
FLUXO_API_PORTA=8081 FLUXO_IMPORTADOR_PORTA=9091 FLUXO_DB_PORTA=5433 mise run up
```

## Testes sem Docker

Os testes de integração da api (`IntegracaoPostgresTest`) usam o Testcontainers e precisam do Docker. Numa máquina
sem Docker, este comando roda os outros testes da api:

```bash
./gradlew :api:test -PsemDocker
```

O CI roda todos.

## Conferir os serviços

Com o banco, a api e o importador no ar:

```bash
curl -s localhost:8080/health
grpcurl -plaintext localhost:9090 grpc.health.v1.Health/Check   # o importador fala gRPC; precisa do grpcurl
curl -s -i -X POST localhost:8080/contas -H 'Content-Type: application/json' -d '{"nome":"Nubank"}'
curl -s "localhost:8080/contas?pagina=0&tamanho=20&nome=nu"
```

O `POST` responde `201` com o cabeçalho `Location` da conta criada. Repetir o mesmo nome responde `409`, e um nome
vazio responde `422`, os dois no formato `application/problem+json`.

As transações ficam dentro da conta. Troque `ID_DA_CONTA` pelo `id` que o `POST` acima devolveu:

```bash
curl -s -i -X POST localhost:8080/contas/ID_DA_CONTA/transacoes -H 'Content-Type: application/json' \
  -d '{"descricao":"Supermercado","valorCentavos":31245,"data":"2026-09-06","tipo":"DESPESA","categoria":"Mercado"}'
curl -s "localhost:8080/contas/ID_DA_CONTA/transacoes?mes=2026-09&tipo=DESPESA&categoria=mercado&tamanho=20"
```

A listagem vem da data mais recente para a mais antiga e aceita os filtros `tipo`, `mes`, `categoria` e `descricao`.
Remover a conta remove as transações dela.

## Documentação da API

A api gera o documento OpenAPI das próprias rotas, com o `describe` do Ktor, e serve a Swagger UI. A documentação
acompanha o código, porque não existe arquivo escrito à mão. Com a api no ar:

| O que | Endereço |
|---|---|
| Swagger UI, para ler as rotas e testá-las pelo navegador | http://localhost:8080/swagger |
| Documento OpenAPI em JSON, para importar no Postman ou no Bruno | http://localhost:8080/openapi.json |

Trocar a porta da api muda a porta dos dois endereços. Com `FLUXO_API_PORTA=8081` no Docker Compose, ou `PORT=8081` ao
rodar pelo Gradle, a Swagger UI passa a ficar em http://localhost:8081/swagger. A página carrega os arquivos da
Swagger UI de unpkg.com, então precisa de internet.

## Imagens e implantação

O CI constrói as imagens da api e do importador em todo pull request. Na `main`, depois que os testes passam, ele
publica as duas no GitHub Container Registry, com a etiqueta do commit e `latest`:

- `ghcr.io/guilhermechaves0/fluxo/api`
- `ghcr.io/guilhermechaves0/fluxo/importador`

Em seguida o job `Migrar o banco` roda `api migrar` com a imagem recém-publicada contra o banco gerenciado, no Neon,
e pede a nova versão ao Render. Esses passos leem os segredos do repositório, em Settings, Secrets and variables,
Actions. Sem os segredos, o job termina verde com um aviso.

| Segredo | Valor |
|---|---|
| `DB_URL` | `jdbc:postgresql://HOST/BANCO?sslmode=require`, com o host e o banco do Neon |
| `DB_USER` | o usuário do banco |
| `DB_PASSWORD` | a senha do banco |
| `RENDER_DEPLOY_HOOK` | o endereço do gancho de implantação do serviço no Render. É opcional: sem ele, a nova versão entra pelo painel |

No Render, o `render.yaml` da raiz descreve a api como um web service do plano gratuito, a partir da imagem publicada,
com `GET /health` como health check. `DB_URL`, `DB_USER` e `DB_PASSWORD` são preenchidos no painel e não ficam no
repositório. O importador não vai para o ar no plano gratuito, então a importação de extrato responde `503` em
produção e o resto da api funciona. As razões estão na [ADR 0005](decisoes/0005-implantacao-com-ghcr-render-e-neon.md).
