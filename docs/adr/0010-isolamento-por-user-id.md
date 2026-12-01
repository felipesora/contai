# 0010 — Isolamento entre usuários por `user_id`

**Status:** Aceita · 2026-12-01

## Contexto
Vários usuários compartilham o mesmo banco. Vazar um lançamento entre usuários é a falha mais grave
possível do sistema.

## Decisão
- Toda tabela de dados tem `user_id` desde a primeira migration, mesmo antes do login existir
  (usa-se um usuário fixo de desenvolvimento).
- O usuário atual vem de um único lugar (`CurrentUser`): fixo hoje, do JWT depois.
- Toda consulta é filtrada por `user_id` por um repositório base.
- Acesso a recurso de outro usuário retorna **404**, não 403, para não revelar que o recurso existe.
- Todo endpoint novo tem teste de integração provando que o usuário A não lê, edita nem exclui dado do B.

## Consequências
- (+) Implementar o login não exige refazer o banco.
- (+) O filtro centralizado reduz o risco de esquecer o `WHERE user_id`.
- (−) Consultas fora do repositório base (SQL nativo, relatórios) precisam aplicar o filtro manualmente.
