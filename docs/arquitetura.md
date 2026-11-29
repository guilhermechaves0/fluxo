# Arquitetura do app

O app do Fluxo é feito em Compose Multiplatform e roda no Android e no desktop com o mesmo código. Este documento
mostra as camadas, o caminho de um dado da api até a tela, e por que escolhi o ViewModel com `StateFlow` para o estado
e o DataStore para guardar os dados no aparelho.

## Módulos

| Módulo | O que tem |
|---|---|
| `shared/` | O domínio do produto em Kotlin puro: `Transacao`, `Categoria`, `Mes`, as regras de validação e as contas do mês. A api usa o mesmo módulo |
| `app/` | O app, com o domínio do app, os dados e a apresentação em `commonMain`. O que depende da plataforma fica em `androidMain` e `jvmMain` |
| `app-android/` | A casca que gera o APK: a `MainActivity` e o manifesto |

## Camadas

```
presentation/   telas em Compose        recebem valores e devolvem eventos
      │  leem o StateFlow com collectAsStateWithLifecycle() e chamam funções do ViewModel
      ▼
presentation/   ViewModels              TransacoesViewModel, ImportacaoViewModel, LancamentoViewModel
      │  conhecem só as interfaces do domínio
      ▼
domain/         interfaces e falhas     RepositorioDeTransacoes, RepositorioDeImportacao, Calendario,
      ▲                                 FalhaNoRepositorio. As entidades vêm de shared/
      │  implementam
data/           repositórios            RepositorioDeTransacoesComCache
                                          ├─ RepositorioDeTransacoesRemoto   Ktor Client e DTOs ──► api
                                          └─ CacheDeTransacoes               DataStore ──► arquivo no aparelho
                                        ApiDoFluxo, a prévia da importação   Ktor Client ──► api

Modulos.kt      raiz de composição: o único arquivo que conhece as três camadas e as liga, com o Koin
```

As dependências apontam para o domínio. O pacote `domain` importa só o `shared` e o `kotlinx.datetime`, sem Compose,
Ktor, DataStore ou Koin. Os DTOs ficam em `data/Dtos.kt`, e o domínio não os conhece. Os ViewModels recebem os
repositórios pelo construtor, e trocar uma implementação é trocar uma linha em `Modulos.kt`.

## O caminho de um dado, da api até a tela

1. O `TransacoesViewModel` é criado e pede a lista ao `RepositorioDeTransacoes`, numa corrotina do `viewModelScope`.
   O estado começa em `Carregando`.
2. Quem responde é o `RepositorioDeTransacoesComCache`. Ele pede ao `RepositorioDeTransacoesRemoto`, que procura a
   conta do app na api, criando-a na primeira vez, busca `GET /contas/{id}/transacoes` página a página e converte
   cada `TransacaoDto` em `Transacao`.
3. Com a resposta em mãos, o repositório grava a lista no `CacheDeTransacoes` e a devolve.
4. Se a rede falha, o repositório lê o cache e devolve a última lista, marcada como desatualizada. Sem nada guardado,
   a falha segue adiante.
5. O ViewModel publica o estado novo: `Sucesso` com as transações, `Vazio`, ou `Erro` com a mensagem da falha.
6. A tela lê o estado com `collectAsStateWithLifecycle()` e desenha uma composição por estado, num `when` sem `else`.
   O resumo do mês já chega calculado no estado, em `VisaoDoMes`: as transações visíveis, as fatias por categoria,
   quanto saiu e quanto entrou.

Na gravação o caminho é o inverso. A tela chama `adicionar` no ViewModel, o repositório faz o `POST`, a lista é relida
e o estado sinaliza que salvou. A tela só fecha depois disso.

## Estado

Uso o ViewModel multiplataforma (`org.jetbrains.androidx.lifecycle`) com `StateFlow`. Cada ViewModel guarda um
`MutableStateFlow` privado e expõe um `StateFlow` imutável, e os eventos da tela são funções do ViewModel. Escolhi
assim por três razões:

- O estado mora fora da composição, então sobrevive à rotação e à ida e volta entre as telas.
- A lógica é testada sem interface. Os testes de ViewModel observam o `StateFlow` com o Turbine, num relógio virtual.
- As telas continuam recebendo valores e devolvendo eventos, e os `@Preview` funcionam sem ViewModel.

O `TransacoesViewModel` fica acima da navegação, e a lista, o detalhe, o formulário e a importação enxergam as mesmas
transações. O `LancamentoViewModel` pertence à entrada do formulário na navegação e volta limpo a cada abertura.

Os estados da tela são uma interface selada, `EstadoTela`:

| Estado | O que a tela mostra |
|---|---|
| `Carregando` | O indicador de progresso, com descrição para o leitor de tela |
| `Vazio` | A tela do mês com a frase de lista vazia e o botão de lançar |
| `Sucesso` | A lista do mês com o resumo |
| `Erro` | A mensagem da falha e o botão Tentar de novo |

Dois avisos não trocam a tela: a faixa de dados desatualizados, quando a lista veio do cache, e o aviso de falha ao
salvar, que mantém os dados na tela.

| Alternativa | Por que descartei |
|---|---|
| Estado em `remember`, acima do `NavHost`, como na Sprint 1 | Morre junto com a Activity, e a lógica só era testável pela interface |
| Um ViewModel por tela, cada um com a sua cópia da lista | A lista, o detalhe e o formulário teriam que se manter iguais por conta própria |
| Uma biblioteca de MVI | Mais uma dependência para um app com três telas com dados |

## Falhas de rede

O repositório traduz as exceções do Ktor em duas falhas do domínio, e cada uma tem a sua mensagem na tela:

| Falha | Quando acontece | O que a pessoa vê |
|---|---|---|
| `SemConexao` | Rede fora, servidor parado, tempo esgotado ou nome que não resolve | A lista guardada, com a faixa de sem conexão. Sem nada guardado, o erro com Tentar de novo |
| `RespostaInvalida` | Resposta 4xx ou 5xx, ou corpo fora do formato | O erro com outra mensagem |

O cliente HTTP desiste de conectar em 3 segundos e de esperar a resposta em 15, para a lista guardada aparecer logo
quando não há rede.

## Dados no aparelho

Escolhi o DataStore porque o app guarda uma coisa só, a última lista recebida, e não consulta nada por campo.

| Assunto | Escolha |
|---|---|
| O que é guardado | A última lista, em JSON no formato da api, e o endereço da api de onde ela veio |
| Onde | O arquivo `transacoes.preferences_pb`, na `filesDir` do app no Android e em `~/.fluxo/` no desktop |
| Quando grava | A cada resposta do servidor, substituindo a anterior |
| Quando lê | Só quando a api não responde |
| Arquivo corrompido ou de outro endereço | Conta como se não houvesse nada guardado |
| Lançamento sem rede | Não fica na fila. O aviso diz que não deu para salvar |

| Alternativa | Por que descartei |
|---|---|
| Room ou SQLDelight | Esquema e migrações para uma lista que é substituída inteira a cada resposta |
| Um arquivo JSON escrito à mão | Eu teria que cuidar da gravação atômica e da leitura concorrente, que o DataStore já resolve |

## Endereço da api

O endereço é definido num lugar só, por plataforma (`data/Endereco.kt`). No desktop, a variável de ambiente
`FLUXO_API` ou a propriedade `-Dfluxo.api` trocam o endereço sem mexer no código. No Android ele é uma constante, e o
padrão `http://localhost:8081` chega à api do computador com `adb reverse tcp:8081 tcp:8081`. O Android só aceita HTTP
sem TLS para `localhost`, `127.0.0.1` e `10.0.2.2`. Uma URL pública precisa ser `https`.

## Testes

Todos rodam no alvo desktop, com `./gradlew :app:jvmTest`, e fazem parte do CI.

| Tipo | Testes | Como |
|---|---|---|
| ViewModel | 24 | Turbine, `StandardTestDispatcher` como `Main` e dublês dos repositórios com demora em tempo virtual |
| Interface | 26 | `compose.ui:ui-test`, com repositórios de teste no lugar dos módulos de produção |
| Repositório remoto | 21 | `MockEngine` do Ktor: sucesso, paginação, erros da api e falhas de conexão |
| Cache | 8 | DataStore numa pasta temporária por teste |
| Módulos do Koin | 5 | O módulo de produção montado e conferido |
| Regras e conversões | 21 | Formulário, filtros, resumo do mês e a prévia da importação |
