# 0002 — Monólito modular em monorepo

**Status:** Aceita · 2026-12-01

## Contexto
Dois desenvolvedores, uma VPS e um domínio pequeno. Microsserviços trariam rede, deploy e
consistência distribuída sem nenhum ganho nessa escala.

## Decisão
- Um único backend, organizado em módulos de domínio: `conta`, `categoria`, `lancamento`,
  `cartao`, `fatura`, `recorrencia`, `usuario`, `shared`.
- Um único repositório com `/backend`, `/frontend` e `/infra`. O CI usa filtro de caminhos para
  buildar só o que mudou.

## Alternativas consideradas
- Microsserviços: complexidade operacional desproporcional.
- Repositórios separados: PRs que mexem em API e tela ficariam divididos.

## Consequências
- (+) Deploy, testes e refatoração simples.
- (+) Uma mudança de ponta a ponta cabe num PR.
- (−) Os limites entre módulos dependem de disciplina; não há barreira física entre eles.
