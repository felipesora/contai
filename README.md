# ContAI

App de controle financeiro pessoal multiusuário.

**Stack:** Quarkus (Java 21) · React + TypeScript · PostgreSQL 17 + pgvector · Docker

> 🚧 Em desenvolvimento — veja o roadmap no GitHub Projects.

## Pré-requisitos

- Docker e Docker Compose
- Java 21 (o Maven vem pelo wrapper `mvnw`)
- Git

## Rodando localmente

1. Clone o repositório e crie o arquivo de ambiente:

   ```bash
   git clone https://github.com/<usuario>/contai.git
   cd contai
   cp .env.example .env
   ```

2. Preencha as senhas no `.env` (`POSTGRES_PASSWORD` e `DB_APP_PASSWORD`, com valores diferentes).
   Preencha também a `DB_URL`, usando a mesma porta de `DB_PORT`:

   ```dotenv
   DB_URL=jdbc:postgresql://localhost:5432/financeiro
   ```

3. Suba o banco:

   ```bash
   docker compose -f infra/docker-compose.yml --env-file .env up -d
   ```

4. Confira se o container está `healthy`:

   ```bash
   docker compose -f infra/docker-compose.yml ps
   ```

## Rodando o backend

Com o banco no ar e a `DB_URL` preenchida no `.env`, carregue as variáveis no terminal e suba a API.
O Quarkus roda em `backend/` e não lê o `.env` da raiz, por isso as variáveis precisam ser carregadas antes.
Execute a partir da raiz do repositório.

Linux, macOS ou Git Bash:

```bash
set -a; source .env; set +a
cd backend
./mvnw quarkus:dev
```

Windows (PowerShell):

```powershell
Get-Content .env | Where-Object { $_ -match '^\s*[^#\s].*=' } | ForEach-Object {
  $k, $v = $_ -split '=', 2
  Set-Item "env:$($k.Trim())" $v.Trim()
}
cd backend
.\mvnw.cmd quarkus:dev
```

As migrations do Flyway são aplicadas ao subir. Em dev, também é criado um usuário fixo (`db/dev`).

- Health: http://localhost:8080/q/health
- Swagger UI (não disponível em produção): http://localhost:8080/q/swagger-ui

### Testes

Precisam do Docker em execução, pois usam um Postgres descartável. Na pasta `backend`:

```bash
./mvnw verify        # no PowerShell: .\mvnw.cmd verify
```

## Estrutura

```
contai/
├── infra/        # docker-compose e scripts de inicialização do banco
├── backend/      # API Quarkus
└── frontend/     # React + Vite (em breve)
```

## Banco de dados

Na primeira subida, `infra/init/01-init.sh` cria:

- o database `financeiro`;
- a role `financeiro_app`, usada pela aplicação (o superusuário nunca é usado pelo app);
- a extensão `vector`.

O acesso ao database é restrito: `CONNECT` é revogado de `PUBLIC` e concedido só a `financeiro_app`.

> ⚠️ O script de init só roda com o volume vazio. Se alterá-lo, recrie o volume
> (**apaga os dados locais**):
>
> ```bash
> docker compose -f infra/docker-compose.yml down -v
> ```

### Verificando a configuração

Conexão da aplicação com o pgvector ativo (deve retornar `financeiro_app` e a versão da extensão):

```bash
docker compose -f infra/docker-compose.yml exec postgres \
  psql -U financeiro_app -d financeiro \
  -c "select current_user, extversion from pg_extension where extname='vector';"
```

Isolamento do database (o segundo comando **deve falhar** com `permission denied`):

```bash
docker compose -f infra/docker-compose.yml exec postgres psql -U postgres -c "CREATE ROLE intruso LOGIN PASSWORD 'x';"
docker compose -f infra/docker-compose.yml exec postgres psql -U intruso -d financeiro -c "select 1;"
docker compose -f infra/docker-compose.yml exec postgres psql -U postgres -c "DROP ROLE intruso;"
```

## Fluxo de contribuição

- Branches a partir da `develop`: `feat/`, `fix/`, `chore/`, `docs/`
- Commits no padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br)
- PR para a `develop` com 1 aprovação

## Licença

[MIT](LICENSE)