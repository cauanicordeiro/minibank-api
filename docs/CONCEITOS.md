# Conceitos por trás do MiniBank

Este documento explica, de forma simples, os conceitos usados no MiniBank.
Cada conceito vem com um exemplo do próprio projeto, para você conseguir
ligar a teoria ao código que está na sua frente.

## 1. Camadas do Spring (Controller → Service → Repository)

Imagine um restaurante:

- **Controller** é o garçom: recebe o pedido (a requisição HTTP), anota
  direitinho e traz a resposta. Ele não cozinha.
- **Service** é a cozinha: onde as regras acontecem ("tem saldo?", "pode
  transferir para si mesmo?").
- **Repository** é a despensa: só busca e guarda ingredientes (dados) no
  banco. Não decide nada.

No MiniBank, quando você chama `POST /transferencias`:

1. `TransferenciaController` recebe o JSON e valida o formato;
2. `TransferenciaService` aplica as regras e faz a transferência;
3. `ContaRepository` busca e salva as contas no banco.

Por que separar? Porque cada parte muda por um motivo diferente. Se amanhã
a API ganhar uma tela web, a cozinha (Service) continua a mesma — só muda o
garçom. E testar fica mais fácil: dá para testar a regra de negócio sem
precisar de HTTP.

**Regra prática:** Controller não tem regra de negócio; Service não conhece
HTTP (não sabe o que é status 404); Repository não decide, só persiste.

## 2. Injeção de dependência

Repare no construtor do `ContaService`:

```java
public ContaService(ContaRepository contaRepository, MovimentacaoRepository movimentacaoRepository) {
    this.contaRepository = contaRepository;
    this.movimentacaoRepository = movimentacaoRepository;
}
```

O `ContaService` não cria os repositórios com `new`. Ele apenas declara:
"para trabalhar, eu preciso disso aqui". Quem entrega os objetos prontos é
o **Spring**, que lê as anotações (`@Service`, `@RestController` etc.),
cria os objetos na inicialização e "injeta" cada um onde é pedido.

Isso se chama **injeção de dependência**, e a vantagem é o desacoplamento:
o Service depende de uma interface (`ContaRepository`), não de uma
implementação concreta. Nos testes, por exemplo, poderíamos trocar o banco
real por um falso sem mudar uma linha do Service.

## 3. JPA e entidades

JPA é a especificação do Java para mapear objetos em tabelas de banco
relacional. A implementação que o Spring Boot usa por padrão é o
**Hibernate**.

Uma **entidade** é uma classe comum com a anotação `@Entity`:

```java
@Entity
@Table(name = "contas")
public class Conta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // ...
}
```

Cada objeto `Conta` corresponde a uma linha da tabela `contas`. Quando você
chama `contaRepository.save(conta)`, o Hibernate gera o `INSERT` ou
`UPDATE` correspondente. Quando chama `findById(1L)`, ele gera o `SELECT` e
monta o objeto de volta.

Detalhes que aparecem no projeto:

- `@ManyToOne` em `Movimentacao.conta`: muitas movimentações pertencem a
  uma conta. No banco, isso vira a coluna `conta_id` (chave estrangeira).
- `@Enumerated(EnumType.STRING)`: salva o enum como texto (`DEPOSITO`,
  `SAQUE`...) em vez de número — mais legível e seguro se a ordem do enum
  mudar um dia.
- `@Version` em `Conta`: bloqueio otimista. O Hibernate guarda um número de
  versão da linha; se duas transações tentarem salvar a mesma conta ao
  mesmo tempo, a segunda percebe que a versão mudou e falha, em vez de
  sobrescrever o saldo em silêncio.

## 4. Transações e rollback

Uma **transação** é um conjunto de operações no banco que funciona como um
bloco indivisível: ou tudo é confirmado (commit), ou tudo é desfeito
(rollback). Não existe meio-termo.

Pense numa transferência de verdade: debitar R$ 300 da Ana e creditar R$ 300
no Bruno são duas operações. Se o sistema cair entre uma e outra, o
dinheiro some. A transação impede isso.

No MiniBank, a anotação `@Transactional` marca esse bloco:

```java
@Transactional
public TransferenciaResponse transferir(TransferenciaRequest requisicao) {
    // busca as contas, confere o saldo, debita, credita, grava o extrato
}
```

Se qualquer exceção não-checada (como `SaldoInsuficienteException`) escapar
do método, o Spring faz **rollback**: o banco volta exatamente ao estado de
antes da chamada. É por isso que, no teste de saldo insuficiente, nenhum
saldo muda e nenhuma movimentação aparece — não foi sorte, foi a transação.

### E o lock (bloqueio)?

Transação sozinha não resolve tudo. Imagine a Ana com R$ 100 e duas
transferências de R$ 80 chegando **ao mesmo tempo**. Sem bloqueio, as duas
poderiam ler "saldo = 100", as duas passariam na conferência, e a conta
terminaria com −R$ 60: dinheiro criado do nada.

Por isso `ContaRepository.buscarPorIdComBloqueio` usa
`@Lock(PESSIMISTIC_WRITE)`, que gera um `SELECT ... FOR UPDATE`: enquanto
uma transação está alterando a conta, a outra espera a vez e só lê o saldo
já atualizado. O teste `transferenciasSimultaneasNaoCriamDinheiro` prova
esse comportamento.

Detalhe fino: na transferência, bloqueamos sempre a conta de **menor id
primeiro**. Se uma transferência A→B e outra B→A bloqueassem em ordens
opostas, cada uma seguraria uma conta e esperaria a outra para sempre
(deadlock). Ordem fixa = sem deadlock.

## 5. Bean Validation

Bean Validation é o mecanismo padrão do Java para declarar regras de
entrada com anotações, em vez de escrever `if` espalhado pelo código:

```java
public record OperacaoRequest(
        @NotNull(message = "valor é obrigatório")
        @Positive(message = "valor deve ser maior que zero")
        @Digits(integer = 15, fraction = 2, message = "valor deve ter no máximo 2 casas decimais")
        BigDecimal valor
) {
}
```

No controller, `@Valid` manda o Spring conferir essas regras antes de o
método ser executado. Se algo falhar, o Spring lança
`MethodArgumentNotValidException`, e o nosso `GlobalExceptionHandler`
transforma isso num JSON de erro padronizado com status 400.

Exemplos no projeto:

- `@Pattern` no CPF: 11 dígitos, com ou sem pontuação;
- `@Positive` no valor de depósito/saque/transferência;
- `@DecimalMin("0.00")` no saldo inicial: não existe conta nascendo negativa.

Validação de formato fica no DTO; regra de negócio (saldo suficiente,
origem diferente do destino) fica no Service. Essa fronteira deixa o código
previsível: entrada malformada nem chega à regra de negócio.

## 6. DTO: por que não devolver a entidade direto?

DTO (Data Transfer Object) é um objeto feito só para transportar dados
entre a API e quem a consome. No MiniBank, a API recebe
`CriarContaRequest` e devolve `ContaResponse` — nunca a entidade `Conta`.

Motivos:

1. **Controle de entrada:** o cliente não consegue mandar um `id` ou um
   `saldo` arbitrário na criação da conta; só os campos do DTO existem.
2. **Controle de saída:** a entidade tem campos internos (como a `versao`
   do bloqueio otimista) que não fazem sentido para quem consome a API.
3. **Evolução independente:** o banco pode mudar (nova coluna, por exemplo)
   sem quebrar o contrato da API, e vice-versa.

Usamos `record` do Java para os DTOs: são classes imutáveis e enxutas,
perfeitas para carregar dados.

## 7. BigDecimal: dinheiro não é double

Em ponto flutuante binário, `0.1 + 0.2` resulta em `0.30000000000000004`.
Para uma calculadora de brinquedo, tudo bem. Para saldo bancário, um
centavo de diferença é bug — e bug em banco vira prejuízo ou processo.

`BigDecimal` representa decimais com exatidão e permite controlar a escala
(número de casas decimais). No MiniBank, todo valor monetário passa por
`Dinheiro.normalizar`, que fixa 2 casas decimais, e as colunas do banco são
`precision = 19, scale = 2`.

## 8. Testes com JUnit e MockMvc

### Testes de serviço (JUnit 5)

`ContaETransferenciaServiceTest` testa as regras com o banco H2 real (sem
mocks): cria contas de verdade, transfere de verdade e confere os saldos no
banco. É o nível certo para provar comportamento transacional — mock não
faz rollback.

Cada teste segue o padrão **arrange → act → assert** (prepara, executa,
confere). Exemplo do rollback:

```java
assertThatThrownBy(() -> transferenciaService.transferir(...))
        .isInstanceOf(SaldoInsuficienteException.class);

// Rollback: nenhum saldo muda e nenhuma movimentação nova aparece.
assertThat(contaService.buscarConta(origem.id()).saldo()).isEqualByComparingTo("100.00");
```

### Testes de API (MockMvc)

`ContaControllerTest` usa o **MockMvc**, que simula requisições HTTP contra
os controllers sem subir um servidor de verdade:

```java
mockMvc.perform(post("/contas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"titular\": \"Ana Silva\", \"cpf\": \"123\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));
```

Assim testamos o contrato da API: status HTTP, formato do JSON de erro,
validações — tudo o que um cliente da API enxerga.

### O teste de concorrência

O teste mais interessante da suíte dispara duas transferências ao mesmo
tempo, a partir da mesma conta, usando duas threads soltas no mesmo
instante (com `CountDownLatch`). Ele garante que exatamente uma passa e o
saldo final está correto. É a prova executável de que o lock funciona.

## Resumo rápido

| Conceito | Onde aparece no MiniBank |
|---|---|
| Camadas | `controller/` → `service/` → `repository/` |
| Injeção de dependência | Construtores de `ContaService` e `TransferenciaService` |
| JPA / entidades | `model/Conta.java`, `model/Movimentacao.java` |
| Transação e rollback | `@Transactional` em `TransferenciaService.transferir` |
| Lock pessimista | `ContaRepository.buscarPorIdComBloqueio` |
| Bean Validation | Anotações nos DTOs de `dto/` + `@Valid` nos controllers |
| DTO | `CriarContaRequest`, `ContaResponse` etc. |
| BigDecimal | `model/Conta.saldo` e `service/Dinheiro.java` |
| Testes | `src/test/java/.../service` e `.../controller` |
