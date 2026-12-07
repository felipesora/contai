# 0004 — Frontend React + TypeScript servido como estático

**Status:** Aceita · 2026-12-01

## Contexto
O app é uma interface autenticada, sem necessidade de SEO ou renderização no servidor.

## Decisão
SPA em React + TypeScript com Vite. Em produção, o build é servido por um container Nginx simples
atrás do Nginx Proxy Manager. Não há Node rodando em produção.

## Alternativas consideradas
- Next.js / SSR: exigiria Node em produção sem benefício para um app logado.

## Consequências
- (+) Imagem pequena e superfície de ataque menor.
- (+) Em desenvolvimento, o proxy do Vite encaminha `/api` para o backend local.
- (−) Toda lógica de autorização precisa estar no backend (o que já é obrigatório de qualquer forma).
