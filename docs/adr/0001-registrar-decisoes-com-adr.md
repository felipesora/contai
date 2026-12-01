# 0001 — Registrar decisões com ADRs

**Status:** Aceita · 2026-12-01

## Contexto
As decisões de arquitetura estavam num documento fora do repositório. Só uma pessoa tinha acesso,
e as ferramentas usadas no desenvolvimento (incluindo o Claude Code) não conseguiam consultá-las.

## Decisão
Decisões caras de mudar ficam em `docs/adr/`, uma por arquivo, versionadas junto com o código e
alteradas por pull request.

## Consequências
- (+) Os dois desenvolvedores e o Claude Code leem a mesma fonte.
- (+) O histórico do raciocínio fica preservado (ADR substituído não é apagado).
- (−) Exige disciplina: decisão nova sem ADR volta a ficar só na cabeça de alguém.
