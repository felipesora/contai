# 0025 — Dias úteis por tipo de movimento e feriados nacionais calculados no código

**Status:** Proposta · 2026-12-18 · Pacotes pela [0015](0015-clean-architecture-pacotes-por-camada.md)

## Contexto
Recorrências (salário, aluguel, assinaturas) e cartões precisam saber em que dia algo cai em cada mês, como
"salário no 5º dia útil". Mas "dia útil" não é uma regra só: para o salário o sábado conta, para pagar um
boleto não. E Carnaval e Corpus Christi não são feriados nacionais, mas os bancos não abrem.

## Decisão
**Dois jeitos de contar dia útil**, conforme o movimento (`TipoMovimento`: `RECEITA` ou `DESPESA`):

| Dia | Receita, como o salário | Despesa, como um boleto | É dia de banco? |
|---|---|---|---|
| Segunda a sexta comum | Conta | Conta | Sim |
| Sábado | Conta | Não conta | Não |
| Domingo | Não conta | Não conta | Não |
| Feriado nacional | Não conta | Não conta | Não |
| Carnaval (segunda e terça) e Corpus Christi | Conta | Não conta | Não |

- Para despesa, dia útil e dia de banco são a mesma coisa.
- Receita que cai em dia sem banco é **antecipada** para o dia de banco anterior; despesa **passa** para o
  próximo dia de banco.

**Feriados calculados no código**, em Java puro no domínio (`domain.shared.model`), sem relógio:
- Data fixa: 01/01, 21/04, 01/05, 07/09, 12/10, 02/11, 15/11, 20/11 e 25/12.
- Sexta-feira Santa: 2 dias antes da Páscoa, que sai do algoritmo gregoriano de Meeus/Jones/Butcher.
- Sem banco, mas não feriado: Carnaval (48 e 47 dias antes da Páscoa) e Corpus Christi (60 dias depois).

**Fora da v1:** feriados estaduais e municipais. Quando um deles mudar a data, a pessoa ajusta a data daquele
mês nas telas de recorrências e cartões.

## Alternativas consideradas
- API externa de feriados: pode sair do ar ou mudar, e o cálculo de uma data passaria a depender da internet.
- Tabela de feriados no banco: alguém teria que preencher todo ano, e um ano esquecido gera datas erradas.
- Um único conceito de dia útil: erraria o salário (que cai no sábado) ou o boleto (que não vence no sábado).

## Consequências
- (+) O cálculo é testável sem banco, sem internet e sem relógio, e serve para qualquer ano.
- (+) Receita e despesa seguem a prática real: salário não espera o banco abrir para ser contado, boleto sim.
- (−) Feriados estaduais e municipais não entram; o ajuste fica manual, mês a mês.
- (−) Um novo feriado nacional exige mudar o código e publicar uma versão. O 20/11 só vale desde 2024, e o
  cálculo não trata anos anteriores, porque serve para datas futuras.
