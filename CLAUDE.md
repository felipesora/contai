# CLAUDE.md — ContAI

App de controle financeiro pessoal multiusuário. Projeto de portfólio de duas pessoas.
Roadmap e decisões de arquitetura ficam fora do repositório; em dúvida sobre escopo, pergunte.

## Stack

- Backend: Quarkus, Java 21, Maven, Hibernate ORM Panache, Flyway — `/backend`
- Frontend: React + TypeScript, Vite — `/frontend`
- Banco: PostgreSQL 17 + pgvector — `/infra`
- Docker Compose local em `infra/docker-compose.yml`

## Comandos

```bash
docker compose -f infra/docker-compose.yml --env-file .env up -d   # banco local
cd backend && ./mvnw quarkus:dev                                   # API
cd backend && ./mvnw verify                                        # testes backend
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

- Nunca ler, exibir ou commitar `.env`. Variáveis novas vão no `.env.example` com valor vazio.
- A aplicação usa a role `financeiro_app`, nunca o superusuário `postgres`.
- Configuração sempre por variável de ambiente; nada de segredo em `application.properties`.

## Código

- Pacotes do backend por módulo de domínio: `conta`, `categoria`, `lancamento`, `cartao`, `fatura`, `recorrencia`, `usuario`, `shared`.
- Erros da API passam pelo ExceptionMapper global, com resposta JSON padrão.
- Frontend: TanStack Query para requisições, React Hook Form + Zod para formulários.
- Toda tela trata os estados de carregando, vazio e erro.
- Nomes de domínio em português (`lancamento`, `fatura`); termos técnicos em inglês (`Repository`, `Service`).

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