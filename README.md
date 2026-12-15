# MiniBank API

API REST de um mini banco digital, construída com **Java 21 + Spring Boot 3**:
contas, depósitos, saques, transferências entre contas e extrato.

O coração do projeto é a **transferência atômica**: o débito na conta de
origem, o crédito na conta de destino e as duas linhas do extrato acontecem
juntos, dentro de uma única transação. Se qualquer parte falhar — por
exemplo, saldo insuficiente — nada acontece: nenhum saldo muda. É o mesmo
princípio que sistemas bancários de verdade usam para nunca "debitar sem
creditar".

## Deploy

A API está no ar em **https://devchat.alwaysdata.net/minibank** (hospedagem alwaysdata, plano gratuito):

```bash
curl https://devchat.alwaysdata.net/minibank/contas
```

Em produção, todos os endpoints vivem sob o prefixo `/minibank` (ex.: `POST /minibank/contas`, `GET /minibank/contas/1/extrato`); localmente, continuam na raiz de `http://localhost:8080`.

O pipeline (`.github/workflows/deploy-alwaysdata.yml`) roda os testes, gera o JAR com Maven e publica a cada push na `main`. Como o plano gratuito tem pouca memória, a JVM roda com heap reduzido e o banco H2 continua em memória: **os dados não persistem entre reinícios** — é uma demonstração pública, não um banco de verdade.

## Tecnologias

- Java 21
- Spring Boot 3.3 (Web, Data JPA, Validation, Actuator)
- H2 (banco em memória para desenvolvimento e testes)
- Maven (com Maven Wrapper)
- JUnit 5, MockMvc e AssertJ (testes)

## Arquitetura

O código segue a arquitetura em camadas clássica do Spring. Cada camada tem
uma responsabilidade só, e a requisição atravessa as camadas de cima para
baixo:

```
HTTP (JSON)
    │
    ▼
┌─────────────┐   recebe a requisição, valida a entrada (@Valid)
│ Controller  │   e devolve status HTTP + JSON. Sem regra de negócio.
└─────────────┘
    │
    ▼
┌─────────────┐   regras de negócio e transações (@Transactional).
│   Service   │   É aqui que saldo insuficiente vira exceção e rollback.
└─────────────┘
    │
    ▼
┌─────────────┐   acesso ao banco via Spring Data JPA.
│ Repository  │   Aqui mora o SELECT ... FOR UPDATE (bloqueio pessimista).
└─────────────┘
    │
    ▼
┌─────────────┐   entidades JPA (Conta, Movimentacao) → tabelas.
│    Model    │   Dinheiro sempre em BigDecimal.
└─────────────┘
```

Pacotes (`com.cauanicordeiro.minibank`):

| Pacote | Papel |
|---|---|
| `controller` | Endpoints REST (`ContaController`, `TransferenciaController`) |
| `service` | Regras de negócio (`ContaService`, `TransferenciaService`) |
| `repository` | Interfaces Spring Data JPA |
| `model` | Entidades JPA e o enum `TipoMovimentacao` |
| `dto` | Objetos de entrada/saída da API (nunca expomos a entidade direto) |
| `exception` | Exceções de domínio + `GlobalExceptionHandler` |

## Como rodar

Pré-requisito: JDK 17 ou superior. O Maven Wrapper baixa o Maven sozinho.

```bash
./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`. Para confirmar:
`curl http://localhost:8080/` → `{"status":"ok","service":"minibank-api"}`.

## Endpoints

### Criar conta — `POST /contas`

```bash
curl -X POST http://localhost:8080/contas \
  -H "Content-Type: application/json" \
  -d '{"titular": "Ana Silva", "cpf": "529.982.247-25", "saldoInicial": 1000.00}'
```

```json
{"id": 1, "titular": "Ana Silva", "cpf": "529.982.247-25", "saldo": 1000.00, "criadaEm": "2026-12-14T20:50:00"}
```

O `saldoInicial` é opcional (padrão: `0.00`). O CPF é validado por formato
(11 dígitos, com ou sem pontuação) e deve ser único.

### Consultar conta — `GET /contas/{id}`

```bash
curl http://localhost:8080/contas/1
```

### Listar contas — `GET /contas`

```bash
curl http://localhost:8080/contas
```

### Depositar — `POST /contas/{id}/depositos`

```bash
curl -X POST http://localhost:8080/contas/1/depositos \
  -H "Content-Type: application/json" \
  -d '{"valor": 250.00}'
```

### Sacar — `POST /contas/{id}/saques`

```bash
curl -X POST http://localhost:8080/contas/1/saques \
  -H "Content-Type: application/json" \
  -d '{"valor": 100.00}'
```

Saque maior que o saldo retorna `422` e não altera nada.

### Transferir — `POST /transferencias`

```bash
curl -X POST http://localhost:8080/transferencias \
  -H "Content-Type: application/json" \
  -d '{"origemId": 1, "destinoId": 2, "valor": 300.00}'
```

```json
{"origemId": 1, "destinoId": 2, "valor": 300.00, "saldoOrigemApos": 850.00, "saldoDestinoApos": 300.00, "dataHora": "2026-12-14T20:51:00"}
```

A transferência é rejeitada (sem tocar em nenhum saldo) quando: origem e
destino são a mesma conta, o valor não é positivo, alguma conta não existe
ou a origem não tem saldo.

### Extrato — `GET /contas/{id}/extrato`

```bash
curl http://localhost:8080/contas/1/extrato
```

```json
[
  {"id": 1, "tipo": "DEPOSITO", "valor": 1000.00, "saldoApos": 1000.00, "descricao": "Saldo inicial", "contaContraparteId": null, "dataHora": "2026-12-14T20:50:00"},
  {"id": 3, "tipo": "TRANSFERENCIA_ENVIADA", "valor": 300.00, "saldoApos": 850.00, "descricao": "Transferência para a conta 2", "contaContraparteId": 2, "dataHora": "2026-12-14T20:51:00"}
]
```

### Erros

Todos os erros seguem o mesmo formato:

```json
{"status": 422, "mensagem": "Saldo insuficiente na conta 1", "timestamp": "2026-12-14T20:52:00"}
```

| Status | Quando |
|---|---|
| 400 | Validação falhou (campo inválido) ou operação inválida (ex.: transferir para a própria conta) |
| 404 | Conta não encontrada |
| 409 | CPF já cadastrado |
| 422 | Saldo insuficiente |
| 500 | Erro interno inesperado |

## Decisões técnicas

- **Dinheiro em `BigDecimal`, nunca `double`.** `double` representa decimais
  de forma aproximada (`0.1 + 0.2` não é exatamente `0.3`). `BigDecimal` é
  exato, e todos os valores são normalizados para 2 casas decimais.
- **Transferência com `@Transactional`.** Débito, crédito e as duas
  movimentações do extrato vivem na mesma transação. Se uma exceção de
  negócio é lançada (ex.: saldo insuficiente), o Spring faz rollback e o
  banco volta exatamente ao estado anterior.
- **Bloqueio pessimista (`SELECT ... FOR UPDATE`) + `@Version`.** Ao alterar
  um saldo, a linha da conta é bloqueada até o fim da transação: duas
  transferências simultâneas na mesma conta são serializadas, nunca leem o
  mesmo saldo ao mesmo tempo. Na transferência, as contas são bloqueadas
  sempre na mesma ordem (menor id primeiro) para evitar deadlock entre
  transferências opostas (A→B e B→A). O `@Version` na entidade adiciona uma
  segunda linha de defesa (bloqueio otimista).
- **DTOs separados das entidades.** A API recebe e devolve DTOs
  (`CriarContaRequest`, `ContaResponse`...), nunca a entidade JPA. Isso
  controla exatamente o que entra (com Bean Validation) e o que sai, sem
  vazar detalhes internos do banco.
- **Extrato com `saldoApos`.** Cada movimentação guarda o saldo logo após a
  operação, como extratos reais fazem.
- **H2 em memória.** Zero instalação para rodar e testar. Para produção,
  bastaria trocar a URL do datasource por PostgreSQL/MySQL — o código JPA
  não muda.

## Testes

```bash
./mvnw test
```

A suíte cobre:

- **Regras de negócio** (`ContaETransferenciaServiceTest`): abertura de
  conta, depósito, saque, transferência atômica, rollback completo em
  saldo insuficiente, CPF duplicado e conta inexistente.
- **Concorrência**: duas transferências simultâneas de R$ 80 a partir de uma
  conta com R$ 100 — exatamente uma passa, a outra é recusada, e o saldo
  final é R$ 20 (sem lock, as duas passariam e o saldo ficaria negativo).
- **API HTTP** (`ContaControllerTest`, com MockMvc): status 201/400/404/422,
  formato padronizado de erro e o fluxo completo transferência → extrato.

## Roteiro de estudo

Abriu o repositório pela primeira vez e quer aprender com ele? Siga esta
ordem — cada passo usa o anterior:

1. **Comece pelo domínio** — `model/Conta.java` e `model/Movimentacao.java`.
   Entenda o que é uma entidade JPA e por que o saldo é `BigDecimal`.
2. **Veja o contrato da API** — a pasta `dto/`. Note como os DTOs de entrada
   usam Bean Validation (`@NotBlank`, `@Positive`, `@Pattern`) e os de saída
   expõem só o necessário.
3. **Leia as regras** — `service/ContaService.java` (depósito e saque) e
   depois `service/TransferenciaService.java`, prestando atenção no
   `@Transactional` e na ordem de bloqueio das contas.
4. **Entenda o acesso ao banco** — `repository/ContaRepository.java`. Repare
   que quase tudo é herdado do `JpaRepository` e que o único método manual
   é o que faz o bloqueio pessimista.
5. **Suba para a borda HTTP** — `controller/ContaController.java` e
   `controller/TransferenciaController.java`. Veja como o controller é fino:
   ele só traduz HTTP em chamada de serviço.
6. **Veja como erros viram JSON** — `exception/GlobalExceptionHandler.java`.
7. **Rode e explore com curl** — suba a aplicação (`./mvnw spring-boot:run`)
   e execute, nesta ordem:
   - criar duas contas (Ana com R$ 1000, Bruno com R$ 0);
   - transferir R$ 300 da Ana para o Bruno e conferir os saldos com
     `GET /contas/{id}`;
   - tentar transferir R$ 5000 e observar o erro `422` — depois confira que
     nenhum saldo mudou;
   - abrir o extrato das duas contas e comparar
     `TRANSFERENCIA_ENVIADA` × `TRANSFERENCIA_RECEBIDA`.
8. **Leia os testes como especificação** — `ContaETransferenciaServiceTest`
   mostra o comportamento esperado de cada regra, incluindo o teste de
   concorrência. Depois, `ContaControllerTest` mostra como testar a API sem
   subir servidor.
9. **Aprofunde os conceitos** — o arquivo
   [`docs/CONCEITOS.md`](docs/CONCEITOS.md) explica, com exemplos deste
   projeto: camadas do Spring, injeção de dependência, JPA, transações e
   rollback, Bean Validation e testes com JUnit/MockMvc.

## Estrutura do projeto

```
minibank/
├── pom.xml
├── mvnw / mvnw.cmd            # Maven Wrapper
├── docs/
│   └── CONCEITOS.md           # guia de conceitos para quem está aprendendo
└── src/
    ├── main/
    │   ├── java/com/cauanicordeiro/minibank/
    │   │   ├── MinibankApplication.java
    │   │   ├── controller/    # ContaController, TransferenciaController, HomeController
    │   │   ├── service/       # ContaService, TransferenciaService
    │   │   ├── repository/    # ContaRepository, MovimentacaoRepository
    │   │   ├── model/         # Conta, Movimentacao, TipoMovimentacao
    │   │   ├── dto/           # requests/responses da API
    │   │   └── exception/     # exceções de domínio + GlobalExceptionHandler
    │   └── resources/
    │       └── application.properties
    └── test/
        └── java/com/cauanicordeiro/minibank/
            ├── controller/    # ContaControllerTest (MockMvc)
            └── service/       # ContaETransferenciaServiceTest (regras + concorrência)
```

## Limitações conhecidas

- Sem autenticação/autorização (o foco é o domínio bancário e a
  consistência das transações).
- Banco H2 em memória: os dados somem ao reiniciar a aplicação.
- CPF validado por formato (11 dígitos), sem conferência dos dígitos
  verificadores.
- Sem paginação no extrato e sem estorno de transferências.
