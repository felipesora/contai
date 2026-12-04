# ContAI — Backend

Para rodar, veja o [README da raiz](../README.md).

## Estrutura de pacotes

Clean Architecture, no padrão `br.com.contai.<camada>.<modulo>`
(veja o [ADR 0015](../docs/adr/0015-clean-architecture-pacotes-por-camada.md)).

| Camada | Conteúdo | Pode depender de |
|---|---|---|
| `domain` | Entidades, regras e interfaces de repositório; Java puro | Nenhuma outra camada |
| `application` | Casos de uso | `domain` |
| `infra` | Spring Data JPA e outros detalhes técnicos | `application`, `domain` |
| `api` | Controllers, DTOs e tratamento de erros (`GlobalExceptionHandler`) | `application`, `domain` |

Módulos: `conta`, `categoria`, `lancamento`, `cartao`, `fatura`, `recorrencia`, `usuario`, `shared`.

`CurrentUser` retorna um usuário fixo nos perfis `dev` e `test` (`CurrentUserFixo`, com `@Profile`). Não há implementação em produção até o login existir.

## Erros

Formato: `{ "status", "erro", "mensagem", "campos" }`

| Situação | Status |
|---|---|
| Validação | 400 |
| `RecursoNaoEncontradoException` (inclui recurso de outro usuário) | 404 |
| `RegraDeNegocioException` | 422 |
| Erro inesperado (detalhe só no log) | 500 |

## Formatação

```bash
./mvnw spotless:apply   # corrige
./mvnw spotless:check   # confere (também roda no verify)
```

## Perfis

| Perfil | Quando | Banco |
|---|---|---|
| `dev` (padrão) | `./mvnw spring-boot:run` | Postgres do compose, lido do `.env` da raiz; roda também `db/dev` |
| `test` | `./mvnw verify` | Container descartável `pgvector/pgvector:pg17` via Testcontainers (precisa de Docker) |
| `prod` | `SPRING_PROFILES_ACTIVE=prod` | `DB_URL`, `DB_APP_USER`, `DB_APP_PASSWORD` do ambiente |

Health: `/actuator/health` (é o único endpoint do Actuator exposto).
