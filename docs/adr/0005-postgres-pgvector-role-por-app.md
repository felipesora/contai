# 0005 — PostgreSQL + pgvector, com database e role por aplicação

**Status:** Aceita · 2026-12-01

## Contexto
O app guarda dados financeiros. A mesma VPS pode hospedar outros sistemas no futuro, e a fase 3
prevê recursos de IA que se beneficiam de busca vetorial.

## Decisão
- Uma instância PostgreSQL 17 (imagem `pgvector/pgvector`), com um database e uma role por aplicação.
- O ContAI usa o database `financeiro` e a role `financeiro_app`, dona do database.
- `REVOKE CONNECT ... FROM PUBLIC`: só a role do próprio app conecta no seu database.
- O superusuário `postgres` é só para administração; a aplicação nunca o usa.
- O banco não publica portas na VPS. Em desenvolvimento, só em `127.0.0.1`.

## Consequências
- (+) Um app comprometido não lê o banco de outro.
- (+) pgvector disponível quando a fase de IA chegar, sem migrar de banco.
- (+) Instância compartilhada economiza memória; um app que crescer pode ganhar container próprio.
- (−) A criação de database e role depende do script de init, que só roda com o volume vazio.
