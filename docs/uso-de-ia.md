# Uso de ferramentas de IA

Mantenho este registro porque as sistemáticas de avaliação de DIM0524 e DIM0547 pedem que cada grupo informe as
ferramentas de IA usadas e as tarefas em que foram aplicadas. Respondo nas apresentações por todo o conteúdo produzido
com ajuda da ferramenta.

## Ferramentas

| Ferramenta | Para que usei |
|---|---|
| Assistente de programação com IA | Ler os repositórios das disciplinas, planejar a sprint, gerar a primeira versão do código e dos textos e revisar a redação |

## Registro da Sprint 0

| Parte do projeto | Como usei a IA | Como verifiquei |
|---|---|---|
| Planejamento | Para ler os cronogramas, as rubricas e o projeto MUSI e montar o plano da sprint | Comparação do plano com as rubricas das duas disciplinas |
| Configuração do build, do CI e dos Dockerfiles | Para gerar os arquivos a partir da estrutura do MUSI e do template oficial de Kotlin Multiplatform | `mise run ci` e execução do GitHub Actions |
| Código de `shared/`, `app/`, `api/` e `services/` | Para gerar a primeira versão das classes, da tela, do parser de extratos, dos testes e dos comentários | Testes, ktlint, detekt, go vet e arch-go no CI, além da leitura do código |
| Proposta, README, ADR e roteiro dos vídeos | Para rascunhar os textos a partir das minhas decisões e revisar a redação | Leitura e revisão dos textos com base nos guias da Sprint 0 |

## Registro da Sprint 1

| Parte do projeto | Como usei a IA | Como verifiquei |
|---|---|---|
| Navegação, formulário de lançamento e detalhe da transação | Para gerar a primeira versão das telas, das rotas e da validação a partir do exemplo `tarefas-compose` da disciplina | Testes de interface e de regra, ktlint e detekt, além do uso do app no celular |
| Deep link | Para declarar o link no grafo de navegação e no manifesto do Android | Link aberto no celular com `mise run run:deeplink` |
| Importação de extratos no importador em Go, na api e no app | Para gerar a primeira versão da leitura de OFX e CSV, das rotas e da tela de importação | Testes com extratos sintéticos de cada banco e importação dos meus extratos reais pelo celular |
| Leitura da fatura do cartão em PDF | Para escrever a leitura a partir de uma versão mascarada do texto da fatura, sem os lançamentos, e para rascunhar a ADR 0002 | Teste com uma fatura sintética e conferência de que a soma lida bate com o total da minha fatura real |
| Categoria do banco na importação | Para usar as seções da fatura do Banco do Brasil e a coluna Categoria do CSV do C6 como categoria | Testes com arquivos sintéticos e conferência na minha fatura real, olhando só os nomes das seções |
| Novo visual e layout em duas larguras | Para montar um plano de design a partir das minhas escolhas de tom, cor, layout e letra, e gerar a primeira versão do tema e das telas | Capturas das telas nos modos claro e escuro e nas duas larguras, testes de interface e uso no celular |
| Teste de arquitetura da api | Para escrever as regras de dependência com o ArchUnit, a partir do teste do projeto MUSI | Import de Ktor posto de propósito num caso de uso: o teste falhou com a mensagem da regra e voltou a passar sem o import |
| Banco de dados e CRUD de contas | Para gerar a primeira versão da migração, do repositório com Exposed, dos casos de uso, das rotas e dos testes, a partir do exemplo `ktor-tarefas` da disciplina e do projeto MUSI, e para rascunhar a ADR 0003 | Testes de unidade e de rota, testes de integração com um PostgreSQL no Testcontainers e chamadas com `curl` à api no Docker Compose, antes e depois de reiniciar o container |
| Transações da conta | Para gerar a primeira versão da segunda migração, do repositório com filtros e paginação, das rotas aninhadas e dos testes, seguindo o que já existia para as contas | Testes de unidade e de rota, testes de integração que conferem a chave estrangeira, a remoção em cascata, os filtros e as restrições do banco, e chamadas com `curl` à api no Docker Compose |
| OpenAPI e Swagger UI da api | Para gerar a primeira versão dos blocos `describe` de cada rota, da rota `/openapi.json`, da Swagger UI e dos testes, a partir do projeto MUSI, e para que os corpos que a api não consegue ler e o extrato acima de 5 MB em multipart deixem de responder 500 | Testes de rota que conferem os caminhos, os erros de cada rota, os tipos dos parâmetros, a Swagger UI, o corpo que não é JSON, o multipart malformado e o extrato de 6 MB enviado como o app envia, uma revisão do código num contexto separado e chamadas com `curl` ao `/openapi.json` e ao `/swagger` com a api no Docker Compose |
| Acessibilidade e deep link sob teste | Para medir o contraste dos contornos nos dois temas, ajustar as cores e escrever a leitura "gasto de" e "entrada de" do valor e do total do dia, além dos testes do deep link e da leitura | Razão de contraste recalculada para os dois temas, testes de interface que conferem a descrição na árvore de semântica, a mesma que o TalkBack lê, e o deep link aberto pelo endereço no teste |
| Erros da api em problem details e entradas que davam 500 | Para gerar a primeira versão do tratamento do 404, do 405 e do 406 que o Ktor devolvia sem corpo, da recusa do caractere nulo, do ano acima de 9999 e do escape de porcentagem inválido na consulta, e dos testes de rota, seguindo o `StatusPages` que já existia, e para ler o id só do caminho, porque `call.parameters` põe a consulta na frente | Testes de rota que conferem o status, o `application/problem+json` e o `type` de cada caso, uma revisão do código num contexto separado, que achou o `?id=` da consulta sobrepondo o id do caminho, `mise run ci` e chamadas com `curl` à api no Docker Compose, com os casos que antes respondiam sem corpo ou com 500 |
| README da Sprint 1 e roteiros dos vídeos | Para rascunhar a seção da sprint, o registro da acessibilidade e os roteiros dos dois vídeos a partir das minhas anotações e do resultado do teste com o TalkBack | Leitura e revisão dos textos e conferência dos checklists com as rubricas das duas disciplinas |

## Registro da Sprint 2

| Parte do projeto | Como usei a IA | Como verifiquei |
|---|---|---|
| gRPC entre a api e o importador | Para gerar a primeira versão do contrato comentado, do uso de `context` no Go, do servidor gRPC com health check, do adaptador da api com prazo e dos testes, a partir do exemplo `avisos-go` da disciplina, e para rascunhar a ADR 0004 | Testes do Go pela pilha gRPC com `bufconn` e de prazo, testes do adaptador contra um servidor gRPC em memória, `mise run ci`, o sistema no Docker Compose com o importador no ar e parado, e uma revisão do código num contexto separado, que achou o limite de 4 MB na resposta do gRPC |
| Imagens, CI e implantação | Para gerar a primeira versão do Dockerfile da api em dois estágios, do subcomando `migrar`, dos jobs que publicam as imagens e migram o banco e do `render.yaml`, a partir dos modelos de implantação da disciplina, e para rascunhar a ADR 0005 | `docker compose up --build` num diretório sem build prévio, com os três serviços saudáveis, o `migrar` contra o banco do compose, `mise run ci` e uma revisão do código num contexto separado, que pediu que a publicação das imagens esperasse os testes |
| ViewModels, estados da tela e camadas do app | Para gerar a primeira versão dos ViewModels com `StateFlow`, dos estados selados, da separação em domínio, dados e apresentação com o Koin e dos testes com o Turbine, a partir do exemplo `tarefas-compose` da disciplina | Testes de ViewModel com relógio virtual, testes de interface, `mise run ci` e uma revisão do código num contexto separado, que achou o id repetido entre dois ViewModels e a conta do resumo ainda dentro da tela |
| Dados da api e cache no aparelho | Para gerar a primeira versão do repositório remoto com o Ktor Client, da tradução das falhas de rede, do cache com o DataStore e dos testes, a partir do exemplo `tarefas-compose` da disciplina, e para rascunhar o `docs/arquitetura.md` | Testes do repositório com `MockEngine`, do cache e dos ViewModels, o repositório exercitado contra a api no Docker Compose com a api no ar e parada, `mise run ci` e uma revisão do código num contexto separado, que achou a tela presa em Carregando depois de uma gravação com falha |
| README e guia de execução da Sprint 2 | Para reorganizar o README nas seções pedidas pela disciplina e rascunhar os exemplos de chamada e o guia do app com a api | As respostas dos exemplos vieram de chamadas feitas ao sistema no Docker Compose, com os três serviços saudáveis e com o importador parado |

## Decisões minhas

A ideia do produto, um assistente de finanças no estilo do Pierre sem Open Finance, foi minha. Discuti o MVP, a
plataforma e as stacks com a ferramenta, e as escolhas finais foram minhas. A gravação dos vídeos também é minha.
