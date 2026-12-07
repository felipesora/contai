# 0012 — CI/CD com GitHub Actions, GHCR e deploy via Tailscale

**Status:** Aceita · 2026-12-01

## Contexto
Princípio do projeto: fazer o deploy cedo e entregar cada funcionalidade em produção pelo pipeline,
sem passos manuais.

## Decisão
- **CI:** todo PR para `develop` ou `main` roda build, lint e testes, com filtro de caminhos.
  Um job `ci-ok` agrega o resultado e é o status check obrigatório.
- **CD:** merge na `main` roda os testes, gera as imagens com tag do SHA do commit, publica no GHCR
  e faz o deploy: o Actions entra na VPS via Tailscale e roda `docker compose pull && docker compose up -d`.
- Após o deploy, `docker image prune -af --filter "until=168h"` limpa imagens com mais de 7 dias.
- Rollback: voltar para a tag anterior e rodar `up` de novo.

## Alternativas consideradas
- Watchtower: atualiza sozinho, mas tira o controle do momento do deploy e do rollback.

## Consequências
- (+) Toda mudança na `main` vai para produção testada e rastreável pelo SHA.
- (−) Uma falha no pipeline bloqueia deploys até ser corrigida.
