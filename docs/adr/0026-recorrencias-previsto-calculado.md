# 0026 — Recorrências com previsto calculado e ocorrência gravada só quando algo acontece

**Status:** Proposta · 2026-12-18 · Usa a [0025](0025-dias-uteis-e-feriados-nacionais.md) e mantém a
[0022](0022-saldo-inicial-e-transferencia-em-duas-linhas.md)

## Contexto
Salário, aluguel e assinaturas se repetem todo mês ou todo ano. A pessoa quer cadastrá-los uma vez e ver, em
cada mês, quanto ainda vai entrar e sair. Pela 0022, todo lançamento já aconteceu: o "previsto" não pode ser um
lançamento. E o valor ou o dia de uma recorrência mudam com o tempo (reajuste do aluguel, troca de emprego).

## Decisão
**O previsto é calculado na hora, e não gravado.** O banco guarda a recorrência (`recorrencia`) e só grava uma
linha em `recorrencia_ocorrencia` quando a pessoa confirma, pula ou ajusta a data de um mês. Ao confirmar, nasce
um lançamento comum, e só ele mexe no saldo. A data de cada mês sai de `RegraDeData` (0025).

**Mês de referência.** Cada ocorrência é identificada pelo mês da regra, e não pelo dia em que cai. Um aluguel do
dia 31 de janeiro de 2027, que é domingo, cai em 01/02, mas continua sendo a ocorrência de janeiro. O banco
impede duas ocorrências do mesmo mês de referência numa recorrência.

**Regras**
- O previsto não mexe no saldo.
- Frequência mensal ou anual; a anual guarda o mês do ano em que cai.
- Tipo, frequência, mês do ano e início não mudam depois de criados. Para trocar, a pessoa encerra a recorrência
  e cria outra. Valor, conta, categoria, nome e regra da data mudam, e a mudança vale para todos os previstos
  ainda não confirmados.
- O início é o mês atual ou um futuro. O fim é opcional e é o último mês de referência, inclusive. Os dois são
  gravados no dia 1 do mês.
- Ocorrência sem lançamento e sem pulo está pendente. Se o lançamento criado pela confirmação for excluído, o
  banco anula só `lancamento_id` (`ON DELETE SET NULL (lancamento_id)`), e o previsto volta a esperar
  confirmação, com a data ajustada mantida.
- A recorrência também pode cair em um cartão: a [0027](0027-cartoes-fatura-calculada.md) diz o que muda.

## Alternativas consideradas
- Gravar todos os previstos: mudar o valor ou a data exigiria reescrever cada previsto pendente, e uma tarefa
  agendada teria de criar os próximos meses.
- Criar o lançamento sozinho na data: se o salário atrasasse, o saldo do app deixaria de bater com o do banco.
- Lançamento com situação "previsto": já descartado na 0022; toda soma de saldo teria de filtrar pela situação.

## Consequências
- (+) Mudar uma recorrência é uma escrita só, e os previstos seguem a mudança sem migração de dados.
- (+) O saldo continua sendo só a soma dos lançamentos (0011 e 0022).
- (+) Sem tarefa agendada: o previsto de qualquer mês, passado ou futuro, sai do mesmo cálculo.
- (−) Listar os previstos de um mês exige calcular a data de cada recorrência ativa e cruzar com as ocorrências.
- (−) Conta e categoria usadas por uma recorrência não podem ser excluídas (o banco recusa); o caso de uso deve
  responder 422 sugerindo arquivar.
- (−) O banco não confere se o mês de referência está entre o início e o fim, se o lançamento é da conta da
  recorrência nem se o início da anual cai no mês do ano: isso fica com os casos de uso.
