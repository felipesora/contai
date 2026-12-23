# 0028 — Painel calculado na hora, num módulo que só lê os outros

**Status:** Proposta · 2026-12-20 · Segue a [0011](0011-dinheiro-bigdecimal-e-saldo-calculado.md), a
[0026](0026-recorrencias-previsto-calculado.md) e a [0027](0027-cartoes-fatura-calculada.md)

## Contexto
O painel é a tela inicial. Ele não tem dado próprio: só lê e soma contas, lançamentos, recorrências e faturas. Os
números precisam bater com as outras telas, e a fatura e a recorrência no cartão podem ser contadas duas vezes se
cada bloco decidir sozinho onde elas entram. Falta definir onde fica esse código e o que cada número soma.

## Decisão
**Módulo novo, `painel`**, nas quatro camadas (0015). Ele lê os outros módulos, e nenhum outro depende dele. A camada
`infra` fica vazia: o painel usa os repositórios dos outros módulos.

**Nada do painel é gravado.** Tudo é calculado na hora (0011), sem tabela, migration nem tarefa agendada.

**A fatura conta uma vez só.** Nos saldos e nas despesas do mês, pelo pagamento ou pelo total. Nos gastos por
categoria, pelas compras.

**Recorrência no cartão conta dentro da fatura**, e nunca na data dela. Se cairia numa fatura já paga, conta na
fatura aberta, onde a confirmação a colocaria.

**Investimento é o que foi aplicado no mês.** Resgate não diminui, então o número nunca é negativo.

**Uma rota por bloco da tela.** Se uma falhar, o resto continua aparecendo.

**Os cards do topo** (`GET /api/painel/saldos`)
- Saldo atual: contas ativas, menos as de investimento. É sempre o de hoje.
- Total investido: contas de investimento ativas. É sempre o de hoje. Passa a ser a soma do valor atual dos produtos,
  com o rendimento, e não mais a dos lançamentos ([0030](0030-investimento-como-conta-com-valor-informado.md)).
- Saldo previsto: como o saldo deve estar no último dia do mês escolhido. Nulo em mês passado, e o mês vai até 24
  meses à frente.
- Saldo previsto = saldo atual + receitas previstas − despesas previstas − faturas a pagar.
- Entra tudo que ainda não foi confirmado nem pago, com data de qualquer dia até o último dia do mês. Os atrasados
  entram, porque o dinheiro ainda vai sair. Previsto pulado não entra.
- Recorrência em conta de investimento ou arquivada não entra: essa conta não está no saldo atual.
- Fatura a pagar = compras da fatura + recorrências de cartão ainda não confirmadas que cairiam nela + crédito da
  anterior (0027). Conta pelo vencimento, já com ajuste: entram as fechadas, as atrasadas, a aberta e as futuras, com
  as parcelas. Com total a favor da pessoa, conta zero, porque o app não recebe dinheiro de fatura, e a seguinte conta
  já abatida.
- As recorrências ainda não confirmadas diminuem o crédito que passa adiante. Os próximos vencimentos mostram o total
  da fatura sem elas, que é o que o pagamento precisa bater.

**Gastos por categoria** (`GET /api/painel/gastos-por-categoria`)
- Pago: as despesas de `GET /api/categorias/totais` no mês. As compras do cartão entram no mês em que a fatura foi
  paga, cada uma na categoria dela, e o pagamento da fatura não entra. A soma do pago é igual às despesas do mês em
  `GET /api/painel/meses`.
- Pagar uma fatura também leva para o pago os itens das que ela quitou junto (0027), no mês do pagamento. Com o crédito
  abatido, o pagamento é menor que as compras daquela fatura, e só com os itens das outras a soma fecha.
- Previsto: recorrências de despesa em conta, pela data; compras, parcelas e recorrências de cartão das faturas não
  pagas, pelo mês do vencimento. Um atrasado fica no mês em que venceu, e não passa para os meses seguintes.
- Uma compra é prevista até a fatura ser paga, e depois é paga: nunca as duas. Se a fatura for paga num mês depois
  do vencimento, a compra sai do previsto de um mês e entra no pago do outro. Os itens de uma fatura sem cobrança
  ficam no previsto do mês em que ela venceu, até serem quitados.
- Estorno diminui o gasto, e uma categoria pode ficar negativa. Receitas não entram. Sem categoria é uma linha
  própria, e categorias arquivadas entram. O mês vai até 24 meses à frente, como nos cards.

**Fatura prevista até fechar** (`GET /api/painel/faturas-previstas`)
- Quanto a fatura atual de cada cartão ativo deve dar: o mesmo "compras + recorrências ainda não confirmadas + crédito
  da anterior" da fatura a pagar, acima. Com o total a favor da pessoa, mostra o crédito, em vez de zero.
- Quem mostra é a tela de Cartões, mas a rota fica aqui: o cálculo é o do saldo previsto, e o módulo `cartao` não pode
  depender do `painel`. É só uma previsão do que está cadastrado: compras que ainda vão ser feitas não entram.
- Recorrência que cairia numa fatura fechada e não paga conta naquela, e não na atual.
- O limite de data é o último vencimento entre as faturas atuais, já com ajuste, e não um número fixo de dias.
- O cartão com a fatura atual já paga ou quitada não tem item. Acontece quando a pessoa paga e depois adia o
  fechamento do cartão.
- Junto vêm a soma e a quantidade das recorrências que entraram. Com quantidade zero, a tela não mostra a previsão.

**Compromissos pendentes num serviço só.** `CompromissosPendentes` devolve, até uma data, as recorrências de conta
pendentes e as faturas não pagas com o total previsto. Os blocos que olham o futuro usam o mesmo serviço, que lê
os pendentes da `CalculadoraDePrevistos` e as faturas de `FaturasDoCartao`, sem uma segunda versão desses cálculos.
O número de consultas não cresce com contas, cartões ou meses.

## Alternativas consideradas
- Somar `GET /previstos` mês a mês: cada resposta traz todos os atrasados de novo, e eles contariam várias vezes.
- Gravar um resumo por mês: ficaria desatualizado a cada lançamento, compra ou ajuste, e precisaria de uma tarefa
  para recalcular.
- Contar a recorrência no cartão pela data dela, como despesa: no mês da fatura ela contaria de novo, e o saldo não
  sai no dia da compra (0027).
- Uma rota só para o painel inteiro: um erro num bloco derrubaria a tela toda.

## Consequências
- (+) Confirmar um previsto ou pagar uma fatura, pelo valor previsto, não muda o saldo previsto: o dinheiro sai do
  previsto e entra no saldo atual. A exceção é o que a pessoa diz que já estava no saldo informado: aí o saldo
  atual não muda, e o previsto sim.
- (+) Os números do painel saem dos mesmos cálculos das outras telas, e corrigir um lugar corrige os dois.
- (−) Cada abertura do painel lê todas as recorrências, ocorrências e compras da pessoa e calcula na memória.
- (−) No mês atual, a soma do previsto dos gastos por categoria pode ser menor que a do card de saldo previsto,
  porque o card inclui os atrasados de outros meses. Não é erro.
- (−) Com um crédito abatido, a soma do previsto de um mês por categoria não é o valor da fatura: o crédito está nos
  itens do mês de onde veio. E o mês do pagamento junta compras de mais de uma fatura.
- (−) A previsão da fatura atual pode ser diferente do total dela mesmo sem recorrência pendente nela: uma pendente na
  anterior diminui o crédito que viria. A tela não mostra a previsão nesse caso, que é raro e difícil de explicar.
- (−) Pagar uma fatura com uma recorrência de cartão pendente dentro dela passa essa recorrência para a fatura
  aberta, e o saldo previsto do mês da fatura paga melhora nesse valor.
