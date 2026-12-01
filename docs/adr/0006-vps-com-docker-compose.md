# 0006 — Hospedagem em VPS com Docker Compose

**Status:** Aceita · 2026-12-01

## Contexto
Projeto pessoal e de portfólio, com orçamento baixo e o objetivo de demonstrar operação
(deploy, backup, monitoramento), não só código.

## Decisão
Contabo Cloud VPS 4 (4 vCPU, 8 GB RAM), Ubuntu LTS, com todos os serviços em containers
orquestrados por Docker Compose. Cada serviço tem logs `json-file` limitados a 3 arquivos de 10 MB.

## Alternativas consideradas
- PaaS (Render, Railway, Fly): menos trabalho, mas custo maior e pouco a mostrar de operação.
- Kubernetes: complexidade sem justificativa para um servidor.

## Consequências
- (+) Custo baixo e espaço para outros sistemas (a stack usa cerca de 1 a 2 GB de RAM).
- (+) Ambiente local e produção usam as mesmas imagens base.
- (−) Hardening, atualizações, backup e monitoramento são responsabilidade nossa.
- (−) Ponto único de falha; aceitável para o uso pessoal.
