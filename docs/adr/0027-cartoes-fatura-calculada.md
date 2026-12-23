# 0027 — Cartões com fatura calculada e pagamento como lançamento próprio

**Status:** Proposta · 2026-12-20 · Usa a [0025](0025-dias-uteis-e-feriados-nacionais.md), segue a ideia da
[0026](0026-recorrencias-previsto-calculado.md) e complementa a
[0022](0022-saldo-inicial-e-transferencia-em-duas-linhas.md)

## Contexto
A pessoa quer cadastrar cartões, lançar compras (à vista ou parceladas) e pagar faturas. O dinheiro não sai da
conta no dia da compra, e sim no do pagamento, e o saldo do app precisa continuar igual ao do banco. Falta
definir o que é gravado de uma fatura e de uma parcela, o que é caro de mudar depois que houver dados.

## Decisão
**Uma compra no cartão não mexe no saldo.** O dinheiro só sai da conta quando a fatura é paga.

**A fatura é calculada, e não gravada.** O total é sempre a soma das compras. O banco só guarda uma linha em
`fatura` quando a pessoa ajusta uma data ou paga.

**O pagamento é um tipo novo de lançamento, `PAGAMENTO_FATURA`**, sempre negativo e sem categoria. Para a pessoa,
ele continua sendo uma despesa. Com o tipo `DESPESA`, apareceria como "Sem categoria", e toda soma por categoria
teria de lembrar de tirá-lo.

**O crédito de uma fatura abate a próxima.** Quando os estornos passam das compras, o que sobra a favor da pessoa
entra no total da fatura seguinte, e o que ainda sobrar passa adiante, por quantos meses for preciso. É o que o
banco faz. Sem isso, o crédito sumiria quando a fatura fechasse, e a seguinte cobraria mais do que o banco.
- O total de uma fatura é a soma dos itens dela mais o crédito da anterior. A situação e o valor do pagamento saem
  desse total.
- O crédito é calculado, como a fatura: não é compra nem lançamento, e não tem coluna. O saldo da conta não muda.
- Uma fatura paga não passa crédito adiante, porque foi paga pelo total.
- Pagar uma fatura **quita junto** as sem cobrança logo antes dela, até a última paga ou uma que ainda deve. O
  crédito delas já foi usado, ou se cancelou com as compras.

**Datas**
- O mês de referência da fatura é o mês do vencimento pela regra. A que vence em 10/01/2027 é a de janeiro, e
  continuaria sendo se a data caísse em outro mês.
- Fechamento e vencimento usam `RegraDeData` com a regra de despesa (0025), e os dois contam do mesmo jeito: por
  dia do mês (dia fixo ou último dia) ou por dia útil. Misturar poderia fazer a fatura fechar depois de vencer.
- O fechamento é do mesmo mês do vencimento quando vem antes dele, e do mês anterior quando vem depois. Fecha 5 e
  vence 10: mesmo mês. Fecha 28 e vence 5: mês anterior. A comparação é entre os dias das regras, e não entre as
  datas calculadas, que o fim de semana pode igualar. Os dois não podem ser o mesmo dia.
- Compra no dia do fechamento vai para a próxima fatura.

**Compras**
- A compra parcelada é uma linha só, com o valor total, o número de parcelas e o mês da primeira fatura. As
  parcelas são calculadas.
- Valores com sinal, como na 0022: compra negativa, estorno positivo.

**Compras parceladas em andamento** (acrescentado em 2026-12-23)
- A pessoa informa o que sabe de cabeça: valor total, em quantas vezes e quantas já pagou. O domínio calcula o que
  falta, igual no cadastro do cartão e na tela avulsa. Pedir "quantas faltam" fazia a pessoa errar a conta.
- O app só pergunta se a parcela da fatura atual já está nele, porque ela pode ter sido somada no valor que a pessoa
  copiou do banco, e contaria duas vezes.
- `valor` e `parcelas` continuam sendo só do que está no app. `parcelas_anteriores` guarda quantas vieram antes e serve
  só para mostrar o número original, como "7 de 10": faturas, limite e painel não a usam.
- A sobra dos centavos é da 1ª parcela da compra original (0011). Se ela não vai ser criada, as que faltam são iguais.
- A tela envia a fatura atual que mostrou. Se ela já fechou, o app recusa: as respostas valiam para outro mês.
- As compras cadastradas antes disso ficam com zero. O número original delas não dá para saber.

**Recorrências no cartão**
- A recorrência cai em uma conta ou em um cartão. No cartão, é sempre despesa, e confirmar cria uma compra à vista
  em vez de um lançamento: o saldo só muda no pagamento da fatura.
- A data não passa para dia de banco, como passa na conta (0025). A cobrança cai no próprio dia, mesmo no domingo, e
  ajustar poderia jogar a compra para a fatura errada.

**Uma fatura paga não muda.** Só a categoria das compras dela pode mudar. Para corrigir, a pessoa exclui o
pagamento: o banco anula só `lancamento_id` (`ON DELETE SET NULL (lancamento_id)`), e a fatura volta a esperar o
pagamento, com as datas ajustadas mantidas.

O total dela também não muda por causa de uma anterior:
- A fatura quitada junto fica fechada do mesmo jeito, para compras e para datas. A que não teve nenhum movimento
  continua aceitando compras, porque não passou crédito.
- Uma fatura que ainda deve, antes de uma paga, aceita mudanças, menos a que deixaria nela um crédito: um estorno
  maior que a dívida, por exemplo.

**Mudar as datas do cartão descarta os ajustes que não servem mais**, os que tirariam os fechamentos de ordem ou
fechariam depois de vencer. Aqueles meses voltam para a regra.

## Alternativas consideradas
- Gravar cada fatura, com uma tarefa agendada para abrir e fechar: o total gravado poderia divergir das compras,
  e uma falha da tarefa deixaria o cartão sem fatura.
- Gravar uma linha por parcela: editar ou excluir uma compra exigiria mexer em até 48 linhas juntas.
- Contar a compra como gasto no dia em que foi feita: os gastos do mês não bateriam com o que saiu do saldo.

## Consequências
- (+) O saldo continua sendo só a soma dos lançamentos (0011 e 0022), sem exceção para cartão.
- (+) Corrigir uma compra corrige a fatura, sem nada para sincronizar e sem tarefa agendada.
- (−) Mostrar uma fatura exige buscar todas as compras do cartão e calcular desde a primeira fatura, porque o crédito
  pode vir de qualquer mês anterior.
- (−) Mudar as regras de data do cartão pode mudar a fatura das compras já lançadas; o caso de uso recalcula.
- (−) O banco não confere estas regras, que ficam com o domínio e os casos de uso: fatura paga que não muda,
  fechamento e vencimento em dias diferentes, ordem das datas ajustadas, última fatura de acordo com o número de
  parcelas, compra antes da primeira fatura do cartão, e se o lançamento ligado à fatura é um
  `PAGAMENTO_FATURA` no valor do total.
