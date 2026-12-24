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

Módulos: `conta`, `categoria`, `lancamento`, `cartao`, `fatura`, `recorrencia`, `investimento`, `painel`, `usuario`, `shared`.

`CurrentUser` devolve o id de quem está logado, lido do access token já validado (`JwtCurrentUser`), em todos os perfis. Toda consulta de dados filtra por ele.

O login usa e-mail e senha, com a sessão em cookies `HttpOnly` (veja o [ADR 0018](../docs/adr/0018-autenticacao-senha-e-aprovacao.md)).

## Erros

Formato: `{ "status", "erro", "mensagem", "campos" }`

| Situação | Status |
|---|---|
| Validação ou requisição malformada | 400 |
| Sem sessão válida, ou e-mail ou senha inválidos | 401 |
| Usuário bloqueado ou sem permissão | 403 |
| `RecursoNaoEncontradoException` (inclui recurso de outro usuário) | 404 |
| `RegraDeNegocioException` | 422 |
| Erro inesperado (detalhe só no log) | 500 |

## Formatação

```bash
./mvnw spotless:apply   # corrige
./mvnw spotless:check   # confere (também roda no verify)
```

## Perfis

O perfil decide qual `application-<perfil>.properties` é carregado por cima do `application.properties`. Todos precisam de `JWT_SECRET` e, enquanto o banco não tem nenhum ADMIN, de `ADMIN_EMAIL` e `ADMIN_INITIAL_PASSWORD`; o `test` já traz valores falsos.

| Perfil | Quando fica ativo | Banco |
|---|---|---|
| `dev` | `./mvnw spring-boot:run` (o `spring-boot-maven-plugin` ativa o `dev`) ou IDE configurada como abaixo | Postgres do compose, lido do `.env.develop` da raiz; roda também `db/dev`, que cria o usuário `dev@contai.local` |
| `test` | `./mvnw verify` (`@ActiveProfiles("test")` nos testes) | Container descartável `pgvector/pgvector:pg17` via Testcontainers (precisa de Docker) |
| `prod` (padrão) | Quando nenhum perfil é informado (`spring.profiles.default=prod`), como no `java -jar` da imagem | `DB_URL`, `DB_APP_USER`, `DB_APP_PASSWORD` do ambiente; não cria o usuário de dev |

O padrão é `prod` de propósito (falha fechada): se a aplicação subir sem perfil informado, ela não cria o usuário nem os dados de dev. Para forçar um perfil, use `SPRING_PROFILES_ACTIVE=<perfil>` ou `--spring.profiles.active=<perfil>`. A primeira linha do log mostra qual perfil está ativo.

### Rodando pela IDE

O botão de rodar da IDE chama o `main` direto, sem passar pelo plugin do Maven, então sobe em `prod` e falha com `DB_URL` não resolvido. Na run configuration da `ContaiApplication` (IntelliJ: *Edit Configurations…*):

- **Active profiles:** `dev` (na edição Community, use *Environment variables* com `SPRING_PROFILES_ACTIVE=dev`)
- **Working directory:** a pasta `backend/` (ex.: `$PROJECT_DIR$/backend`), porque o `application-dev.properties` lê o `.env.develop` pelo caminho relativo `../.env.develop`

Ao subir, o log deve mostrar `The following 1 profile is active: "dev"`.

Health: `/actuator/health` (é o único endpoint do Actuator exposto).
