# 0019 — Nomes em português no banco e no domínio

**Status:** Proposta · 2026-12-09 · Ajusta os nomes da [0018](0018-autenticacao-google-senha-e-aprovacao.md)

## Contexto
O CLAUDE.md pede nomes de domínio em português e termos técnicos em inglês, mas não diz onde fica a
fronteira. Ao detalhar a migration de usuários (issue #58), os nomes saíram misturados: `usuario` no
singular ao lado de `refresh_tokens` no plural, `family_id` ao lado de `familia_expira_em`, e valores
como `PENDING` e `USER`. Nomes de tabela, coluna e valores gravados no banco são caros de mudar depois
que há dados em produção, então a regra precisa estar definida antes das próximas tabelas.

## Decisão
**Em português:** nomes de tabela (no singular), coluna, constraint e índice; valores de enum gravados
no banco; e as classes, campos e enums do domínio no Java.

**Continuam como estão:**
- `user_id` em toda tabela de dados, como fixado na [0010](0010-isolamento-por-user-id.md).
- Nomes definidos por padrão externo: claims do JWT (`sub`, `iat`, `exp`, `ver`), `google_sub`,
  cookies (`access_token`, `refresh_token`, `XSRF-TOKEN`) e cabeçalhos HTTP.
- Termos técnicos usados como sufixo ou tipo, como no CLAUDE.md: `Repository`, `Service`, `id`, `hash`, `token`,
  `url`. A ordem das palavras segue o português: `hash_senha`, `url_foto`.
- O prefixo de rotas `/api/auth/*` da 0018.

**Nomes da 0018 que passam a valer:**

| Na 0018 | Passa a ser |
|---|---|
| tabela `refresh_tokens` | `token_renovacao` |
| `role`: `USER`, `ADMIN` | `papel`: `USUARIO`, `ADMIN` |
| `status`: `PENDING`, `APPROVED`, `REJECTED`, `BLOCKED` | `situacao`: `PENDENTE`, `APROVADO`, `RECUSADO`, `BLOQUEADO` |
| `tokenVersion` | `versaoToken` (coluna `versao_token`) |
| `senhaTemporaria` | sem mudança (coluna `senha_temporaria`) |
| família de tokens | `familia_id` |

O restante da 0018 (fluxos, prazos, transições e regras) continua valendo sem mudança.

## Alternativas consideradas
- Tudo em inglês no banco e no código: padrão comum, mas contraria a regra de domínio em português
  que o projeto já segue (`usuario`, `lancamento`, `fatura`).
- Traduzir também `user_id` para `usuario_id`: mais consistente, mas exige mudar a 0010 e o repositório
  base que filtra por usuário; o ganho não paga a troca.
- Reescrever a 0018: mais simples de ler, mas ADR aceito não é reescrito (ver `README.md`).

## Consequências
- (+) Uma regra só para todas as tabelas futuras; o vocabulário do banco é o mesmo das conversas e das issues.
- (+) Os valores de enum aparecem em português no banco, nos logs e nas respostas da API.
- (−) Quem ler a 0018 precisa consultar esta tabela para saber o nome real das colunas e valores.
- (−) Algumas palavras em inglês continuam (`user_id`, `google_sub`, `token`, `hash`), por padrão externo ou técnico.
