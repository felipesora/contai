# 0031 — "Posso comprar?" com regra fixa e gasto do dia a dia descontado

**Status:** Aceita · 2026-12-30 · Usa a [0028](0028-painel-calculado-na-hora.md) e segue a
[0011](0011-dinheiro-bigdecimal-e-saldo-calculado.md)

## Contexto
A pessoa digita o valor de uma compra e quer saber se ela cabe e como pagar: à vista ou em quantas vezes no cartão,
sem juros. O saldo previsto (0028) só conhece o que está cadastrado. Mercado, transporte e lazer que ainda vão
acontecer ficam de fora, e pareceriam dinheiro sobrando: o app aprovaria compras que não cabem.

## Decisão
**Regra fixa, sem IA.** Os mesmos dados dão sempre a mesma resposta, com os números que levaram a ela. A regra fica em
`AvaliadorDeCompra`, em Java puro, e os limites dela, em `LimitesDaCompra`.

**Nada é gravado.** A compra avaliada é uma `Compra` só na memória, que passa pelos mesmos cálculos de fatura das
reais. Assim, fechamento, ajuste de datas e crédito de estorno valem sem uma segunda versão.

**O saldo é projetado dia a dia, e vale o menor deles**, por pelo menos 90 dias e até a última parcela. O fim do mês
esconderia a véspera do salário.

**O gasto do dia a dia é descontado, e a pessoa não informa nada.** É a média do que ela registrou nos últimos 90
dias, fora o que já está na projeção: recorrências confirmadas e compras parceladas. O valor inicial do cartão também
fica de fora, porque são semanas de gasto num dia só.

**Com menos de 30 dias de uso, o app não recomenda.** Ele ainda não conhece os gastos, então só mostra a conta e
quanto sobraria por dia. "Conta negativa" e "esperar" valem mesmo assim: os gastos que faltam só piorariam.

**Receita atrasada não conta**, ao contrário do saldo previsto do painel, que não muda. Aprovar uma compra com um
dinheiro que não chegou é pior que recusar, e a resposta avisa.

**Se a fatura atual já foi paga, a compra é avaliada na seguinte.** Ao criar uma compra de verdade, o app recusa e a
pessoa escolhe outra fatura.

**De onde vem cada número**

| Número | Origem |
|---|---|
| Parcelas até 30% da renda | [Idec](https://idec.org.br/consultas/dicas-e-direitos/conheca-as-dicas-do-Idec-para-evitar-o-endividamento-e-a-inadimplencia) e [Serasa](https://www.serasa.com.br/credito/blog/comprometimento-renda/). O Serasa conta a fatura inteira; aqui entram só as parcelas e a compra nova, porque o resto já está no gasto do dia a dia |
| Comparar o desconto com o valor presente das parcelas | Planejador CFP Albert Takahashi, [neste artigo](https://www.spacemoney.com.br/educacao-financeira/pagar-a-vista-ou-parcelar-desconto-compensa/) |
| Menor saldo em vez do fim do mês, 7 dias de folga, menor número de parcelas, 30 e 90 dias de uso, 10% da renda para gasto baixo, 180 dias procurando uma data | Escolha do projeto, sem fonte externa |

## Alternativas consideradas
- Perguntar a um modelo de IA: a resposta mudaria de uma vez para outra e não daria para conferir a conta.
- Pedir uma estimativa de gastos à pessoa: quase ninguém sabe o número, e um chute baixo aprova o que não cabe.
- Usar o saldo previsto do fim do mês: não vê os gastos do dia a dia nem o pior dia.
- Somar as parcelas por fora das faturas: erraria com crédito de estorno e com fatura já paga.

## Consequências
- (+) Dá para explicar cada resposta com os números que a tela mostra.
- (+) Corrigir o cálculo de fatura ou de recorrência corrige esta tela também.
- (−) Uma compra grande e fora do comum, sem parcelar, aumenta a média por até 90 dias.
- (−) O estorno de uma compra que não está na média, como uma parcelada ou de mais de 90 dias, diminui o gasto e deixa
  a resposta otimista por até 90 dias. O app não liga o estorno à compra, e por isso não separa os casos.
- (−) O valor inicial do cartão é reconhecido pela descrição. Se a pessoa a mudar, ele entra na média.
- (−) Quem não registra os gastos recebe uma resposta otimista. O aviso de gasto baixo só pega os casos extremos.
- (−) A taxa do CDI fica em `application.properties` e precisa ser atualizada à mão quando a Selic muda.
- (−) Os centavos que sobram da divisão ficam na primeira parcela. No limite exato, uma compra um centavo maior pode
  caber numa opção em que a menor não coube.
