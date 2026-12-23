# 0030 — Investimento como conta, com valor informado e rendimento calculado

**Status:** Proposta · 2026-12-23 · Complementa a [0011](0011-dinheiro-bigdecimal-e-saldo-calculado.md) e abre
exceções à [0022](0022-saldo-inicial-e-transferencia-em-duas-linhas.md) para contas de investimento

## Contexto
Um investimento é uma conta do tipo `INVESTIMENTO`, misturada com as outras na tela Contas. O app sabe quanto foi
aplicado, mas não quanto rendeu. Quando o banco mostra um valor maior, a única saída é "Corrigir saldo de hoje", que
joga o rendimento no saldo inicial e mistura os dois.

Vamos ter uma tela Investimentos, em que cada investimento é um **produto** (ex.: CDB do Nubank). A pessoa registra
aplicações e resgates e, de tempos em tempos, informa quanto o produto vale. Falta definir onde o produto e esse valor
ficam gravados e como se chega ao rendimento.

## Decisão
**O produto continua sendo uma linha de `conta`**, com tipo `INVESTIMENTO`. Aplicar e resgatar são transferências em
duas linhas de `lancamento` (0022). Assim, transferência, extrato, Lançamentos e painel continuam funcionando, e os
dados que já existem não precisam de conversão.

**O que se separa é o código.** Módulo novo `investimento`, nas quatro camadas (0015), com rotas em
`/api/investimentos` e a feature `investimento` no frontend (0020). Ele depende de `conta` e `lancamento`, e nenhum
dos dois depende dele. O `painel` pode ler o módulo (0028).

**O valor informado fica numa tabela própria, `valor_produto`**, com um valor por produto e dia. Ele não é lançamento,
porque nenhum dinheiro entrou nem saiu: não aparece em Lançamentos nem nos gráficos. É o valor **líquido**, já sem
imposto, que é o que cairia na conta. Isso é uma orientação na tela, porque o app não tem como conferir.

**Os quatro números são calculados, e nunca gravados** (0011). O valor informado é um dado digitado, como o
`saldo_informado` da conta.

| Número | Como se calcula |
|---|---|
| Aplicado | `SALDO_INICIAL` do produto + tudo que entrou por transferência |
| Resgatado | Tudo que saiu por transferência, em valor positivo |
| Valor atual | Último valor informado + entradas − saídas feitas **depois** dele. Sem valor informado, é a soma dos lançamentos |
| Rendimento | Valor atual + resgatado − aplicado. Pode ser negativo |

Sem nenhum valor informado, o app ainda não sabe o rendimento, e não mostra zero.

**Ordem no mesmo dia.** Uma transferência conta como feita depois do valor informado se a data dela é maior, ou se é a
mesma data e ela foi criada depois (`lancamento.criado_em >= valor_produto.informado_em`).

**Resgate total.** O app grava o valor resgatado como valor informado e depois cria a transferência, na mesma
transação. O produto termina em zero, e o que veio a mais aparece como rendimento.

Exemplo, com os números depois de cada passo:

| Passo | Aplicado | Resgatado | Valor atual | Rendimento |
|---|---|---|---|---|
| Aplica R$ 1.000 | 1.000 | 0 | 1.000 | ainda não se sabe |
| Informa que vale R$ 1.030 | 1.000 | 0 | 1.030 | 30 |
| Resgata tudo, e caem R$ 1.050 na conta | 1.000 | 1.050 | 0 | 50 |

**O que um produto aceita.** Só aplicação, resgate e valor informado.
- Receita, despesa e recorrência são recusadas.
- Transferência direta entre dois produtos deixa de ser criada.
- Movimentação não pode ser anterior ao cadastro do produto (`data_referencia`): o que veio antes já está no valor
  aplicado que a pessoa informou.
- O que já existe continua valendo. Uma transferência antiga entre produtos conta como entrada em um e saída no outro.
  Receita e despesa antigas mudam o valor atual, mas não o aplicado nem o resgatado.

**Exceções à 0022, só para produto**
- O valor atual não é `SUM(valor)`. No exemplo acima, a soma dos lançamentos termina em −50, e o produto vale zero.
  Quem precisa do valor de um produto usa o cálculo do módulo `investimento`, e não a soma de saldo das contas.
- A `data_referencia` é o início do acompanhamento do produto, e não sempre o dia em que o saldo foi informado. No
  produto criado já com uma aplicação, ela é a data dessa aplicação, que pode ser passada, e o saldo inicial é zero.
- Corrigir o valor aplicado inicial muda o `saldo_informado` e recalcula o `SALDO_INICIAL`, mas não move a
  `data_referencia` para hoje. Movê-la faria as transferências já registradas contarem como incluídas nesse valor.

## Alternativas consideradas
- Tabela própria de produtos: obrigaria a refazer transferência, extrato, Lançamentos e painel, e a migrar dados reais.
- Guardar o rendimento como `RECEITA`: inflaria as receitas do mês com dinheiro que não caiu na conta.
- Calcular o rendimento pelo CDI: depende de um serviço externo e não serve para ações.

## Consequências
- (+) O rendimento aparece sem virar receita e sem mexer no saldo das contas comuns.
- (+) Corrigir ou apagar uma aplicação, um resgate ou um valor informado corrige os quatro números.
- (−) `conta` guarda duas coisas com regras diferentes, e somar os lançamentos de um produto dá um número errado sem
  nenhum erro aparecer.
- (−) O valor atual só é tão novo quanto a última informação da pessoa. A tela mostra a data dela.
- (−) Uma aplicação registrada com atraso, na mesma data de um valor informado que já a incluía, é somada de novo. O
  valor atual fica maior até a pessoa informar outro, ou informar de novo o daquele dia.
- (−) Quem já usou "Corrigir saldo de hoje" num investimento tem rendimento misturado no aplicado, e precisa corrigir o
  valor à mão.
