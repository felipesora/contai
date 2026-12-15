# 0011 — Dinheiro em `BigDecimal` e saldo calculado

**Status:** Aceita · 2026-12-01

## Contexto
O critério de sucesso do app é bater centavo a centavo com o banco real. Ponto flutuante gera
erros de arredondamento, e um saldo armazenado pode ficar dessincronizado dos lançamentos.

## Decisão
- Valores monetários em `BigDecimal` no Java e `NUMERIC(12,2)` no banco. Nunca `double`/`float`.
- Moeda única: real (BRL).
- O saldo de uma conta é sempre calculado (saldo inicial + lançamentos pagos), nunca armazenado.
  Saldo inicial e "lançamentos pagos" estão definidos na [0022](0022-saldo-inicial-e-transferencia-em-duas-linhas.md).
- Parcelamento: o centavo restante fica na primeira parcela; editar uma parcela altera só ela, e o
  total da compra passa a ser a soma das parcelas.

## Consequências
- (+) Sem erros de arredondamento e sem saldo dessincronizado.
- (+) Editar um lançamento antigo corrige o saldo automaticamente.
- (−) Cada consulta de saldo faz uma soma; resolvido com índice. Se ficar lento, um novo ADR pode
  introduzir snapshots mensais.
