# Fluxo

O Fluxo é um assistente de finanças pessoais para Android. Para saber para onde foi o dinheiro do mês, as saídas
comuns são digitar cada gasto numa planilha ou ligar o banco a um aplicativo por Open Finance. O Fluxo usa o arquivo
que o banco já entrega: lê o extrato em OFX ou CSV e a fatura do cartão em PDF e mostra o mês organizado por
categoria.

O sistema tem um app e dois serviços. O app, em Compose Multiplatform, mostra o mês, recebe lançamentos manuais e
envia o extrato. A api, em Ktor, guarda as contas e as transações num PostgreSQL. O importador, em Go, lê os arquivos
de extrato, e a api fala com ele por gRPC.

É o projeto integrador de duas disciplinas do Bacharelado em Engenharia de Software da UFRN, em 2026.2. Uso o mesmo
repositório nas duas, como no projeto de referência [MUSI](https://github.com/fmarquesfilho/musi).

| Disciplina | Pastas avaliadas |
|---|---|
| DIM0524 Desenvolvimento de Sistemas para Dispositivos Móveis | `app/`, `app-android/` e `shared/` |
| DIM0547 Desenvolvimento de Sistemas Web II | `api/`, `services/` e `protos/` |

## Equipe

| Nome | Matrícula | GitHub | Papel |
|---|---|---|---|
| Guilherme Chaves | 20250071106 | [@guilhermechaves0](https://github.com/guilhermechaves0) | Product Owner e desenvolvedor |

Faço o projeto sozinho e apresento na coorte B, online. Declarei a integração entre as duas disciplinas na
[proposta](docs/proposta.md).

## Sprint 2

Nesta sprint, a última do semestre, o importador em Go virou um serviço gRPC com o contrato em Protocol Buffers. A
api chama o importador com prazo e continua respondendo quando ele está fora. O CI publica as imagens dos dois
serviços e aplica as migrações no banco gerenciado. No app, o estado foi para ViewModels, os dados vêm da api e a
última lista fica guardada no aparelho, para o app abrir sem rede.

| Item | Link |
|---|---|
| Quadro da sprint | [github.com/users/guilhermechaves0/projects/2](https://github.com/users/guilhermechaves0/projects/2/views/1?filterQuery=sprint%3A2) |
| Vídeo de DIM0524 (Móveis) | [youtu.be/EfcjQS8qs8s](https://youtu.be/EfcjQS8qs8s) |
| Vídeo de DIM0547 (Web II) | [youtu.be/FulF02EL6mc](https://youtu.be/FulF02EL6mc) |
| Arquitetura do app | [docs/arquitetura.md](docs/arquitetura.md) |
| Decisões de arquitetura | [ADR 0004](docs/decisoes/0004-importador-em-go-por-grpc.md), sobre o importador em Go, e [ADR 0005](docs/decisoes/0005-implantacao-com-ghcr-render-e-neon.md), sobre a implantação |
| Contrato gRPC | [protos/fluxo/importador/v1/importador.proto](protos/fluxo/importador/v1/importador.proto) |
| APK de debug | [github.com/guilhermechaves0/fluxo/releases](https://github.com/guilhermechaves0/fluxo/releases/latest) |
| Registro de uso de IA | [docs/uso-de-ia.md](docs/uso-de-ia.md) |

## Arquitetura

```
              ┌───────────────────────────────┐
              │  app (Compose Multiplatform)  │  app/ e app-android/ (DIM0524)
              └───────────────┬───────────────┘
                              │  REST: HTTP e JSON
                              ▼
              ┌───────────────────────────────┐
              │  api (Ktor, porta 8080)       │  api/ (DIM0547)
              └───────┬───────────────┬───────┘
   gRPC, com prazo    │               │  SQL: Exposed, com migrações do Flyway
   de 10 s por chamada▼               ▼
  ┌─────────────────────────┐   ┌─────────────────────────┐
  │  importador (Go, 9090)  │   │  PostgreSQL 17 (5432)   │
  └─────────────────────────┘   └─────────────────────────┘
   services/ e protos/           container no Docker Compose, Neon no ar

  shared/   domínio em Kotlin, o mesmo no app e na api
```

O app só conhece a api. A api chama o importador numa rota, a prévia da importação (`POST /importacoes/previa`), e
traduz os erros do gRPC em respostas HTTP: arquivo que o importador não consegue ler vira `422`, arquivo grande
demais vira `413` e importador fora do ar vira `503`. As contas e as transações não passam por ele, então continuam
funcionando sem o serviço Go. A [ADR 0004](docs/decisoes/0004-importador-em-go-por-grpc.md) explica por que a leitura
de extratos fica num processo separado.

As camadas do app, os estados da tela e a cópia local dos dados estão em [docs/arquitetura.md](docs/arquitetura.md).

## No ar

A api está no ar no Render, a partir da imagem que o CI publica no GitHub Container Registry, com o banco num
PostgreSQL gerenciado, no Neon.

| O que | Endereço |
|---|---|
| Api | https://fluxo-api-vbvy.onrender.com |
| Health check | https://fluxo-api-vbvy.onrender.com/health |
| Swagger UI | https://fluxo-api-vbvy.onrender.com/swagger |
| Documento OpenAPI | https://fluxo-api-vbvy.onrender.com/openapi.json |

O plano gratuito desliga o serviço depois de 15 minutos sem uso, então a primeira resposta pode levar cerca de um
minuto. A api ainda não tem login, por isso o banco no ar só recebe dados de exemplo.

A cada merge na `main`, o [workflow de CI](.github/workflows/ci.yml) faz a implantação sem passo manual:

1. Roda os testes das duas stacks e o `buf lint`.
2. Constrói as imagens e publica as duas, com a etiqueta do commit e `latest`, em
   `ghcr.io/guilhermechaves0/fluxo/api` e `ghcr.io/guilhermechaves0/fluxo/importador`.
3. No job `Migrar o banco`, roda `api migrar` com a imagem recém-publicada contra o banco do Neon.
4. Pede a nova versão ao Render pelo gancho de implantação.

O [`render.yaml`](render.yaml) descreve o serviço: plano gratuito, a imagem do GHCR e `GET /health` como health check.
A connection string, o usuário e a senha do banco ficam nos segredos do GitHub Actions e nas variáveis do serviço no
Render. Nenhum deles está no repositório.

O importador não vai para o ar. No plano gratuito do Render, um serviço não recebe gRPC de outro, então em produção a
prévia da importação responde `503` e as contas e as transações funcionam. As razões e as alternativas estão na
[ADR 0005](docs/decisoes/0005-implantacao-com-ghcr-render-e-neon.md), e as execuções do workflow na `main` ficam em
[Actions](https://github.com/guilhermechaves0/fluxo/actions/workflows/ci.yml?query=branch%3Amain).

## Pré-requisitos

Para subir a api, o importador e o banco, basta o Docker com o Compose. Nada mais precisa estar instalado, porque
os dois serviços compilam dentro dos containers.

Para desenvolver, rodar os testes e abrir o app:

| Ferramenta | Versão | Para quê |
|---|---|---|
| Docker | Testado com o 29.4 e o Compose 5.1 | Subir os serviços e rodar os testes de integração da api |
| [mise](https://mise.jdx.dev) | 2026.9 | Instala o JDK 21 (Temurin), o Go 1.27, o buf 1.71.0 e o arch-go 1.7.0, nas versões do `mise.toml` |
| SDK do Android | plataforma 37 (`platforms;android-37.0`) | Gerar o APK. Instalado pelo Android Studio |
| Celular Android com depuração USB, ou emulador | Android 8 ou mais recente | Opcional: o app também abre no desktop |

## Como rodar

### Os serviços

```bash
git clone https://github.com/guilhermechaves0/fluxo.git && cd fluxo
docker compose up --build
```

A primeira construção leva alguns minutos, porque a api compila com o Gradle dentro do container. Quando termina,
`docker compose ps` mostra os três serviços como `healthy`:

| Serviço | Endereço | O que é |
|---|---|---|
| `fluxo-api` | http://localhost:8080 | A api REST. A Swagger UI fica em `/swagger` e o OpenAPI em `/openapi.json` |
| `fluxo-importador` | `localhost:9090` | O importador, que fala gRPC |
| `fluxo-db` | `localhost:5432` | O PostgreSQL, com usuário, senha e banco `fluxo` |

A api aplica as migrações do Flyway ao subir, então o banco vazio chega ao esquema atual sem passo manual. Para
apagar os dados e começar de novo, use `docker compose down -v`.

A api lê a configuração de variáveis de ambiente. O Docker Compose já define todas, e os padrões servem para rodar
fora do container:

| Variável | Padrão | Exemplo no ar |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/fluxo` | `jdbc:postgresql://HOST/BANCO?sslmode=require` |
| `DB_USER` | `fluxo` | o usuário do banco gerenciado |
| `DB_PASSWORD` | `fluxo` | a senha, guardada como segredo |
| `PORT` | `8080` | definida pela plataforma |
| `FLUXO_IMPORTADOR_ENDERECO` | `localhost:9090` | `fluxo-importador:9090` no Docker Compose |

Se uma porta já estiver ocupada na máquina, dá para trocar só a porta do host:

```bash
FLUXO_API_PORTA=8081 FLUXO_IMPORTADOR_PORTA=9091 FLUXO_DB_PORTA=5433 docker compose up --build
```

### O app, apontando para a api

O app procura a api em `http://localhost:8081`, para não disputar a porta 8080 com outros servidores da máquina.
Suba os serviços com a api nessa porta e abra o app:

```bash
FLUXO_API_PORTA=8081 docker compose up --build -d --wait
mise trust && mise install
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
mise run run:app
```

| Onde o app roda | Como apontar para a api |
|---|---|
| Desktop | A variável `FLUXO_API` troca o endereço sem mexer no código: `FLUXO_API=http://localhost:8080 mise run run:app` |
| Celular por USB | `adb reverse tcp:8081 tcp:8081` faz o `localhost` do aparelho chegar à api do computador. Depois, `mise run run:android` |
| Emulador | Trocar a constante de `app/src/androidMain/kotlin/br/ufrn/fluxo/data/Endereco.android.kt` por `http://10.0.2.2:8081` |

Para instalar sem compilar, o APK de debug está na [release mais recente](https://github.com/guilhermechaves0/fluxo/releases/latest).
Ele usa o mesmo endereço, então também precisa do `adb reverse`.

Com a api parada, o app abre com a última lista recebida e avisa que ela pode estar desatualizada.

O passo a passo completo, com todas as tarefas do `mise`, está em [docs/COMO-RODAR.md](docs/COMO-RODAR.md).

## Como testar

```bash
mise run test    # as quatro suítes abaixo, na ordem
mise run ci      # lint, build e testes, como no GitHub Actions
```

| Comando | O que a suíte cobre |
|---|---|
| `./gradlew :shared:jvmTest` | As regras do domínio compartilhado: validação dos lançamentos e as contas do mês |
| `./gradlew :api:test` | 108 testes do serviço principal: unitários dos casos de uso, integração com um PostgreSQL de verdade num container (Testcontainers), o teste de arquitetura com ArchUnit, que falha se o domínio importar Ktor, banco ou gRPC, o cliente gRPC contra um servidor em memória e as rotas com os erros em problem details |
| `./gradlew :app:jvmTest` | 105 testes do app no alvo desktop: 24 de ViewModel com Turbine e dublês dos repositórios, 26 de interface, 21 do repositório remoto com respostas simuladas e 8 do cache |
| `cd services && go test -race ./...` | O importador: leitura de OFX, CSV e PDF com arquivos de exemplo, o servidor gRPC com os erros virando códigos de status e o comportamento sob prazo |

Os testes de integração da api precisam do Docker. Sem ele, `./gradlew :api:test -PsemDocker` roda os demais.

O `mise run lint` roda ktlint e detekt no Kotlin, gofmt, go vet e arch-go no Go e `buf lint` no contrato. O CI roda
os mesmos comandos em todo pull request e constrói as duas imagens.

## Exemplos de chamada

Com os serviços no ar pelo Docker Compose. Todas as rotas estão na Swagger UI, em http://localhost:8080/swagger.

Criar uma conta:

```bash
curl -s -i -X POST localhost:8080/contas -H 'Content-Type: application/json' -d '{"nome":"Nubank"}'
```

```
HTTP/1.1 201 Created
Location: /contas/b285adc8-642c-4799-9c53-d233924ea64c
Content-Type: application/json

{"id":"b285adc8-642c-4799-9c53-d233924ea64c","nome":"Nubank"}
```

Repetir a mesma chamada devolve o erro no formato problem details:

```
HTTP/1.1 409 Conflict
Content-Type: application/problem+json

{"type":"https://fluxo.ufrn.br/erros/conflito","title":"Conflito com o que já está gravado","status":409,"detail":"já existe uma conta com o nome \"Nubank\"","instance":"/contas"}
```

Lançar uma transação na conta e listar o mês, trocando `ID_DA_CONTA` pelo `id` devolvido acima:

```bash
curl -s -X POST localhost:8080/contas/ID_DA_CONTA/transacoes -H 'Content-Type: application/json' \
  -d '{"descricao":"Supermercado","valorCentavos":31245,"data":"2026-09-06","tipo":"DESPESA","categoria":"Mercado"}'
curl -s "localhost:8080/contas/ID_DA_CONTA/transacoes?mes=2026-09&tamanho=20"
```

```json
{"itens":[{"id":"82b58384-7806-4083-8375-7ea4b2044001","descricao":"Supermercado","valorCentavos":31245,"data":"2026-09-06","tipo":"DESPESA","categoria":"Mercado"}],"pagina":0,"tamanho":20,"total":1}
```

Ler um extrato, sem gravar. É a rota em que a api chama o importador por gRPC:

```bash
curl -s -X POST localhost:8080/importacoes/previa -F arquivo=@services/importador/dominio/testdata/nubank-conta.csv
```

```json
{"formato":"CSV","origem":"Nubank (conta)","transacoes":[
  {"id":"imp-nubank-6a1f0000-0000-4000-8000-000000000001","descricao":"Transferência recebida pelo Pix - EMPRESA EXEMPLO","valorCentavos":450000,"data":"2026-09-05","tipo":"RECEITA"},
  {"id":"imp-nubank-6a1f0000-0000-4000-8000-000000000002","descricao":"Compra no débito - PADARIA EXEMPLO","valorCentavos":4590,"data":"2026-09-06","tipo":"DESPESA"}],
 "ignorados":[{"posicao":4,"motivo":"valor inválido: \"abc\""}]}
```

Com o importador parado (`docker compose stop fluxo-importador`), a mesma chamada responde em cerca de 2 segundos, e
as outras rotas seguem respondendo:

```
HTTP/1.1 503 Service Unavailable
Content-Type: application/problem+json

{"type":"https://fluxo.ufrn.br/erros/importador-indisponivel","title":"Importador indisponível","status":503,"detail":"O importador de extratos não respondeu.","instance":"/importacoes/previa"}
```

## Vídeos

| Sprint | DIM0524 (Móveis) | DIM0547 (Web II) |
|---|---|---|
| 2 | [youtu.be/EfcjQS8qs8s](https://youtu.be/EfcjQS8qs8s) | [youtu.be/FulF02EL6mc](https://youtu.be/FulF02EL6mc) |
| 1 | [youtu.be/QDT6kR2T33U](https://youtu.be/QDT6kR2T33U) | [youtu.be/yrVUfd3lPBk](https://youtu.be/yrVUfd3lPBk) |
| 0 | [youtu.be/8J29oE8NZKk](https://youtu.be/8J29oE8NZKk) | [youtu.be/PD6YycyKgCg](https://youtu.be/PD6YycyKgCg) |

## Sprint 1

Na Sprint 1, o app ganhou as telas do MVP, ligadas por um grafo de navegação com rotas tipadas e um deep link, o tema
claro e escuro, o layout em duas larguras e a leitura por TalkBack. A api passou a gravar contas e transações num
PostgreSQL com migrações do Flyway, com validação, erros em problem details e a documentação OpenAPI gerada das
rotas. A importação de extrato veio antes do previsto: o app envia o arquivo para a api, e o importador em Go lê OFX,
CSV e a fatura em PDF do Banco do Brasil.

| Item | Link |
|---|---|
| Quadro da sprint | [github.com/users/guilhermechaves0/projects/2](https://github.com/users/guilhermechaves0/projects/2/views/1?filterQuery=sprint%3A1) |
| Vídeo de DIM0524 (Móveis) | [youtu.be/QDT6kR2T33U](https://youtu.be/QDT6kR2T33U) |
| Vídeo de DIM0547 (Web II) | [youtu.be/yrVUfd3lPBk](https://youtu.be/yrVUfd3lPBk) |
| Decisões de arquitetura | [docs/decisoes/](docs/decisoes/), com a ADR 0003 sobre a persistência |

### Deep link

`fluxo://transacao/{id}` abre o detalhe de uma transação. O id é o que a api devolve ao criar a transação e aparece
no `GET /contas/{id}/transacoes`. Com o app instalado no celular:

```bash
mise run run:deeplink ID_DA_TRANSACAO
```

O Voltar leva para a lista, e não para fora do app, porque a navegação monta a pilha a partir do destino inicial.

### Acessibilidade

O que conferi e ajustei na Sprint 1:

- As cores vêm só dos papéis do tema. Os pares de texto e fundo ficam acima de 4,9:1 de contraste nos dois modos. O
  contorno dos chips e dos campos estava em 1,9:1 e subiu para mais de 3:1.
- Todo elemento interativo sem texto tem descrição: os botões de mês, o botão de adicionar e a barra de gastos por
  categoria, que o leitor de tela lê por extenso.
- O valor de cada transação e o total do dia passaram a ser lidos como gasto ou entrada, porque a diferença estava só
  na cor e no sinal.
- Os títulos de cada tela são marcados como cabeçalho, e a troca de mês e os passos da importação são anunciados.
- Os alvos de toque têm pelo menos 48 dp: os componentes do Material 3 garantem, e as linhas da lista e do painel de
  categorias têm 48 dp ou mais de altura.
- Teste com o TalkBack num Galaxy A54, em 16/10: percorri a lista, o detalhe, o formulário e a importação com o
  leitor ligado, comparando o que ele falava com o roteiro de leituras esperadas de cada elemento. Nada divergiu.

## Sprint 0

Na Sprint 0, entreguei a primeira tela do aplicativo, a api com dados em memória e o parser de extratos do serviço Go.

| Item | Link |
|---|---|
| Proposta | [docs/proposta.md](docs/proposta.md) |
| Vídeo de DIM0524 (Móveis) | [youtu.be/8J29oE8NZKk](https://youtu.be/8J29oE8NZKk) |
| Vídeo de DIM0547 (Web II) | [youtu.be/PD6YycyKgCg](https://youtu.be/PD6YycyKgCg) |

## Checklist da Sprint 2

### DIM0524 (Móveis)
- [x] ViewModels com `StateFlow`, camadas `domain`, `data` e `presentation` e repositórios por interface
- [x] Estados Carregando, Vazio, Sucesso e Erro numa interface selada, refletidos na tela
- [x] Dados da api com Ktor Client e DTOs separados, com falta de conexão e resposta inválida tratadas à parte
- [x] Cópia local: o app abre sem rede com a última lista
- [x] 24 testes de ViewModel com Turbine e 26 de interface, no CI
- [x] `docs/arquitetura.md`, README e APK de debug numa release
- [x] Vídeo 5 min

### DIM0547 (Web II)
- [x] Microsserviço em Go com a responsabilidade justificada na ADR 0004
- [x] Contrato Protobuf comentado, `buf lint` no CI, stubs gerados e a api chamando com prazo e erro tratado
- [x] Api no ar no Render com o banco no Neon, imagens e migração pelo CI, segredos fora do repositório e api que responde sem o Go
- [x] `docker compose up --build` sobe tudo do zero, com testes unitários, de integração e de arquitetura no CI
- [x] README, OpenAPI por URL, ADRs 0004 e 0005 e licença
- [x] Vídeo 5 min

## Checklist da Sprint 1

### DIM0524 (Móveis)
- [x] Todas as telas do MVP
- [x] Navigation Compose: rotas tipadas, com argumento, e um deep link
- [x] Material 3 com modo claro e escuro
- [x] Layout adaptado a dois tamanhos de janela, sem quebra
- [x] Acessibilidade: descrição de conteúdo, cores pelos papéis do tema, alvos de 48 dp e teste com o TalkBack
- [x] Formulário com validação
- [x] Vídeo 5 min

### DIM0547 (Web II)
- [x] CRUD de duas entidades com relacionamento
- [x] Camadas separadas: o domínio não importa framework nem infraestrutura
- [x] Migrações Flyway, sem geração automática de schema
- [x] Validação, problem details e OpenAPI
- [x] Vídeo 5 min

## Checklist da Sprint 0

### DIM0524 (Móveis)
- [x] Repositório público, app compila e roda nos alvos Android e desktop
- [x] CI verde: ktlintCheck + detekt
- [x] docs/proposta.md com justificativa de plataforma-alvo e backend
- [x] 1 tela em Compose com componente próprio
- [x] Coorte (A/B), integração e intenção de multiplataforma declaradas
- [x] Vídeo 5 min

### DIM0547 (Web II)
- [x] Monorepo público: api/ services/ protos/ docs/ mise.toml docker-compose.yml
- [x] mise run build && mise run test passam localmente
- [x] CI verde (build dos dois stacks)
- [x] docs/proposta.md com justificativa Ktor×Quarkus e serviço principal×Go
- [x] Coorte (A/B) e integração declaradas
- [x] Vídeo 5 min

## Licença

O código está sob a licença [Apache 2.0](LICENSE).
