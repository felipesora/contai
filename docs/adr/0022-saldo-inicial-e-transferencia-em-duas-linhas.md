# 0022 — Saldo inicial pelo saldo de hoje e transferência em duas linhas

**Status:** Proposta · 2026-12-15 · Complementa a [0011](0011-dinheiro-bigdecimal-e-saldo-calculado.md)

## Contexto
A 0011 diz que o saldo é calculado como "saldo inicial + lançamentos pagos", mas não define de onde vem
o saldo inicial nem o que é um lançamento pago. Pedir o saldo de uma data passada obriga a pessoa a
saber quanto tinha no mês anterior e quais lançamentos já entraram nesse valor; na prática ela só sabe
quanto tem hoje. Também falta definir como uma transferência entre contas é gravada, o que é caro de
mudar depois que houver dados.

## Decisão
**Valor com sinal.** Todo lançamento pertence a uma conta e guarda o valor com sinal: + entrada,
− saída. O saldo da conta é `SUM(valor)` dos lançamentos dela. O `tipo` só classifica o lançamento
no painel e não entra no cálculo.

| Tipo | Sinal | No painel |
|------|-------|-----------|
| `RECEITA` | + | Receita |
| `DESPESA` | − | Gasto, na categoria dele |
| `TRANSFERENCIA` | + ou − (≠ 0) | Nem receita nem gasto |
| `SALDO_INICIAL` | + ou − | Nem receita nem gasto |
| `PAGAMENTO_FATURA` | − | Gasto, nas categorias das compras da fatura ([0027](0027-cartoes-fatura-calculada.md)) |

**Todo lançamento já aconteceu.** Não existe situação pago/previsto no lançamento. O "previsto" do
painel vem das faturas abertas e das recorrências que ainda não geraram lançamento; quando acontecem,
viram lançamentos. Assim, "lançamentos pagos" da 0011 são todos os lançamentos da conta. Por isso
receita, despesa e transferência com data depois de hoje são recusadas, ao criar e ao editar (422);
"hoje" é o dia no fuso de São Paulo, não no relógio UTC da aplicação.

**Saldo inicial pelo saldo de hoje.** Ao criar a conta, a pessoa informa quanto tem nela hoje.
- A conta guarda `saldo_informado` e `data_referencia` (o dia em que o valor foi informado).
- O sistema cria um único lançamento `SALDO_INICIAL` por conta, com data anterior a todos os outros
  e valor calculado: saldo informado − soma dos lançamentos já incluídos no saldo informado.
- Um lançamento está incluído no saldo informado conforme a data dele:
  - anterior à `data_referencia`: incluído;
  - igual à `data_referencia`: o formulário pergunta, e a resposta fica em
    `incluido_no_saldo_inicial` (padrão: não);
  - posterior: não incluído.
- Criar, editar ou apagar um lançamento incluído recalcula o `SALDO_INICIAL`, e o saldo atual continua
  igual ao informado.
- O `SALDO_INICIAL` não é editado nem apagado direto. Para corrigir, a pessoa edita o "saldo de hoje":
  o sistema grava o novo valor, move a `data_referencia` para hoje e recalcula.
- Na correção, todo lançamento de hoje que já existe na conta passa a contar como incluído no saldo
  informado (`incluido_no_saldo_inicial = true`): o valor que a pessoa informa já tem esses lançamentos.
  Numa transferência, só muda a linha da conta corrigida. O que for lançado depois da correção segue a
  resposta do formulário.

**Transferência em duas linhas.** Uma transferência são dois lançamentos `TRANSFERENCIA` ligados pelo
mesmo `transferencia_id`: um negativo na conta de origem e um positivo na de destino, de mesmo valor
absoluto. As duas linhas são criadas, editadas e apagadas juntas, na mesma transação. Origem e destino
são contas diferentes do mesmo usuário. Aplicação e resgate de investimento são
transferências, e o valor de um investimento e o rendimento dele seguem a [0030](0030-investimento-como-conta-com-valor-informado.md),
que também traz as exceções a esta ADR para conta de investimento.

## Alternativas consideradas
- Saldo inicial de uma data escolhida pela pessoa: o cálculo é mais simples, mas ela teria de saber o
  saldo de uma data passada e quais lançamentos já entraram nele.
- Saldo inicial como coluna da conta, sem lançamento: o saldo deixa de ser só `SUM(valor)` e toda
  consulta de saldo e de extrato precisa somar a coluna à parte.
- Situação pago/previsto no lançamento: duplicaria o que faturas e recorrências já representam, e
  toda soma de saldo teria de filtrar pela situação.
- Transferência numa linha só, com `conta_origem_id` e `conta_destino_id`: o saldo de uma conta deixa
  de ser a soma dos lançamentos dela e passa a depender de duas colunas.
- Valor sempre positivo, com o sinal vindo do tipo: o saldo precisaria de `CASE` por tipo, e a
  transferência precisaria de outro campo para dizer o sentido.

## Consequências
- (+) A pessoa cadastra a conta com um único número, e o saldo do app bate com o do banco desde o
  primeiro dia.
- (+) Lançar algo antigo completa o histórico do mês sem mudar o saldo atual.
- (+) Saldo e extrato são somas simples sobre `lancamento`, com ou sem transferências.
- (−) O `SALDO_INICIAL` é um lançamento calculado: toda escrita em lançamento incluído no saldo
  informado tem de recalculá-lo na mesma transação.
- (−) A pergunta de inclusão no dia da referência é um passo a mais no formulário, nesse dia.
- (−) Uma linha de transferência sozinha faz dinheiro aparecer ou sumir; o banco não impede isso,
  só o caso de uso.
