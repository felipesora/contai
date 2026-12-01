# 0014 — Fluxo Git com `develop` padrão e `main` em produção

**Status:** Aceita · 2026-12-01

## Contexto
Dois desenvolvedores revisando um ao outro, e todo merge na `main` vai para produção (ADR 0012).
O GitHub só fecha issues automaticamente (`Closes #n`) em merges na branch padrão.

## Decisão
- `develop` é a branch padrão; todo trabalho entra nela por PR com 1 aprovação e CI verde, via squash.
- `main` representa produção; recebe a `develop` por PR de release (merge commit), semanalmente.
- Branches `feat/`, `fix/`, `chore/`, `docs/`; mensagens em Conventional Commits.
- Um item do roadmap = uma issue = uma branch = um PR pequeno.
- Força de push e exclusão bloqueadas nas duas branches.

## Consequências
- (+) Issues fecham no merge na `develop`, e o board reflete o estado real.
- (+) PRs abrem apontando para a `develop` por padrão, o que evita mandar código direto para produção.
- (−) O PR de release precisa ter a base trocada manualmente para `main`.
- (−) O workflow de deploy precisa declarar `branches: [main]` explicitamente.
