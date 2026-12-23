# CLAUDE.md — ContAI

App de controle financeiro pessoal multiusuário. Projeto de portfólio de duas pessoas.
Decisões de arquitetura ficam em `docs/adr/`; o trabalho a fazer fica nas issues do GitHub.

## Stack

- Backend: Spring Boot, Java 21, Maven, Spring Data JPA, Flyway, Actuator — `/backend` (ADR 0017)
- Frontend: React + TypeScript, Vite — `/frontend`
- Banco: PostgreSQL 17 + pgvector — `/infra`
- Docker Compose local em `infra/docker-compose.yml`

## Decisões e tarefas

- Antes de mudar algo estrutural (stack, banco, auth, infra, fluxo Git), leia o ADR relacionado em `docs/adr/`.
  Não contrarie um ADR aceito: se achar que ele está errado, diga e proponha um novo ADR.
- Decisão nova e cara de mudar → proponha um ADR usando `docs/adr/template.md` com o próximo número.
- Trabalhe sempre a partir de uma issue. Consulte com o `gh`:
  ```bash
  gh issue view <n>                    # detalhes e checklist
  gh issue list --label etapa-1        # issues da etapa
  gh issue list --assignee @me         # minhas issues
  ```
- Pode comentar na issue e marcar itens do checklist que concluiu. Não feche nem crie issues sem pedir.
- PR referencia a issue com `Closes #<n>` no corpo.

## Comandos

```bash
docker compose -f infra/docker-compose.yml --env-file .env.develop up -d   # banco local
cd backend && ./mvnw spring-boot:run                              # API (perfil dev)
cd backend && ./mvnw verify                                        # testes backend (precisa de Docker: Testcontainers)
cd frontend && npm run dev                                         # frontend
cd frontend && npm run lint && npm run build                       # checagem frontend
```

## Regras do domínio (não negociáveis)

- Dinheiro: sempre `BigDecimal` no Java e `NUMERIC(12,2)` no banco. Nunca `double`/`float`.
- Toda tabela de dados tem `user_id`. Toda consulta filtra pelo usuário atual via `CurrentUser`.
- Acesso a recurso de outro usuário retorna **404**, não 403.
- Saldos são calculados a partir dos lançamentos, nunca armazenados.
- Mudança de schema só por nova migration Flyway (`V<n>__descricao.sql`). Nunca editar migration já mergeada.

## Segurança

- Nunca ler, exibir ou commitar `.env` (produção) nem `.env.develop` (desenvolvimento). Variáveis novas vão no `.env.example` com valor vazio.
- A aplicação usa a role `financeiro_app`, nunca o superusuário `postgres`.
- Configuração sempre por variável de ambiente; nada de segredo em `application.properties`.

## Código

- Pacotes do backend: `br.com.contai.<camada>.<modulo>` (ADR 0015). Camadas: `domain`, `application`, `infra`, `api`; dependências apontam para dentro (`api` não acessa `infra`; `domain` é Java puro).
- Módulos: `conta`, `categoria`, `lancamento`, `cartao`, `fatura`, `recorrencia`, `investimento`, `painel`, `usuario`, `shared`.
- Erros da API passam pelo `GlobalExceptionHandler` (`@RestControllerAdvice`), com resposta JSON padrão.
- Frontend: TanStack Query para requisições, React Hook Form + Zod para formulários.
- Toda tela trata os estados de carregando, vazio e erro.
- Nomes de domínio em português (`lancamento`, `fatura`); termos técnicos em inglês (`Repository`, `Service`).
- Comentários só onde o código não se explica sozinho: regra de negócio não óbvia, decisão que tem um porquê ou trecho complexo. Não comente o que o nome ou o próprio código já dizem.

## Testes

- Regra de negócio nova vem com teste unitário.
- Endpoint novo tem teste de isolamento: usuário A não acessa dado do usuário B.
- Rode os testes antes de dizer que terminou.

## Git

- Branch a partir da `develop`: `feat/`, `fix/`, `chore/`, `docs/` + descrição curta.
- Conventional Commits, em português.
- PRs pequenos, um assunto por PR. Não faça commit nem push sem pedir.

## Como trabalhar aqui

- Somos dois aprendendo: explique o porquê de decisões não óbvias.
- Antes de mudanças grandes (várias pastas ou arquivos), proponha o plano e espere confirmação.
- Não adicione dependência nova sem perguntar.