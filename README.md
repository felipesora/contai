# ContAI

[![CI](https://github.com/felipesora/contai/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/felipesora/contai/actions/workflows/ci.yml)

App de controle financeiro pessoal multiusuário: contas, lançamentos, cartões, recorrências e investimentos num
lugar só, com um painel que mostra quanto você tem hoje e quanto deve ter no fim do mês.

**Stack:** Spring Boot 4 (Java 21) · React 19 + TypeScript · PostgreSQL 17 · Docker · Cloudflare Tunnel · GitHub Actions

![Painel do ContAI, com saldos, próximos vencimentos, gastos por categoria e gráficos do mês e do ano](docs/imagens/painel.png)

> 🚧 Em desenvolvimento. As telas deste README usam dados fictícios.

## Sumário

- [Funcionalidades](#funcionalidades)
- [Telas](#telas)
- [Como os módulos se conectam](#como-os-módulos-se-conectam)
- [Arquitetura do app](#arquitetura-do-app)
- [Banco de dados](#banco-de-dados)
- [Infraestrutura](#infraestrutura)
- [Segurança](#segurança)
- [Rodando localmente](#rodando-localmente)
- [Fluxo de contribuição](#fluxo-de-contribuição)
- [Documentação](#documentação)

## Funcionalidades

| Módulo | O que faz |
| --- | --- |
| **Painel** | A carteira, no topo, mostra o que é mais urgente (conta atrasada, vencendo ou dinheiro que vai faltar), deixa pagar por ali e pode ser fechada até a próxima visita. Saldo atual, saldo previsto no fim do mês e total investido. Próximos vencimentos, gastos por categoria (pago e previsto) e gráficos do mês e do ano. |
| **Contas** | Conta corrente, poupança e dinheiro. Você informa quanto tem hoje, e o app calcula o saldo inicial. Extrato por mês, correção de saldo e arquivamento. |
| **Lançamentos** | Receitas, despesas e transferências entre contas. Busca e filtros por tipo, conta e categoria. |
| **Categorias** | Lista própria de cada pessoa, com 14 categorias iniciais. Mostra o total do mês em cada uma. |
| **Cartões** | Limite disponível, datas de fechamento e vencimento, compras à vista ou em até 48 parcelas, parceladas já em andamento e estornos. |
| **Faturas** | Calculadas a partir das compras. Mostram o valor previsto até fechar, aceitam ajuste de datas e são pagas por uma das contas. O crédito de uma fatura abate a próxima. |
| **Recorrências** | Receitas e despesas mensais ou anuais, em conta ou cartão, por dia fixo, dia útil ou último dia do mês. A cada mês, você confirma, pula ou ajusta a data. |
| **Posso comprar?** | Diz se uma compra cabe e qual a melhor forma de pagar, à vista ou em até 12 parcelas, a partir do saldo, das contas previstas, das faturas e dos gastos do dia a dia. Compara o menor saldo de cada mês em cada opção. |
| **Investimentos** | Produtos como CDB, Tesouro e fundos, com aplicações e resgates. Você informa quanto o produto vale, e o app calcula o rendimento. |
| **Usuários** | Cadastro com aprovação de um ADMIN, que também recusa, bloqueia, promove e gera senhas temporárias. |

Também há tema claro, escuro, do sistema ou por horário, um botão para ocultar os valores e instalação como app no celular.

### Regras que valem para o sistema todo

- **Saldo nunca é gravado.** É sempre a soma dos lançamentos. O valor de um investimento parte do último valor informado.
- **Compra no cartão não mexe no saldo.** O dinheiro só sai da conta no pagamento da fatura.
- **Previsto não é lançamento.** Uma recorrência só vira lançamento ou compra quando a pessoa confirma.
- **Dias úteis e feriados nacionais** são calculados no código. Receita em dia sem banco é antecipada; despesa passa para o próximo.
  No cartão, a cobrança fica no próprio dia.
- **Dinheiro é exato:** `BigDecimal` no Java e `NUMERIC(12,2)` no banco.

## Telas

| Lançamentos | Novo lançamento |
| --- | --- |
| ![Lista de lançamentos do mês com filtros](docs/imagens/lancamentos.png) | ![Formulário de novo lançamento](docs/imagens/novo-lancamento.png) |
| **Contas** | **Extrato da conta** |
| ![Contas e saldo disponível](docs/imagens/contas.png) | ![Extrato mensal de uma conta](docs/imagens/extrato.png) |
| **Cartões** | **Fatura** |
| ![Cartões com fatura atual e fatura a pagar](docs/imagens/cartoes.png) | ![Fatura aberta com as compras](docs/imagens/fatura.png) |
| **Recorrências** | **Compras parceladas** |
| ![Previstos do mês com ações de pagar, pular e ajustar](docs/imagens/recorrencias.png) | ![Compras parceladas e quanto falta pagar](docs/imagens/parceladas.png) |
| **Posso comprar?** | **Formas de pagar** |
| ![Resposta da avaliação de uma compra, com a melhor forma de pagar](docs/imagens/posso-comprar.png) | ![Comparação de cada parcelamento com o menor saldo de cada mês](docs/imagens/posso-comprar-formas.png) |
| **Investimentos** | **Detalhe do investimento** |
| ![Total investido e rendimento por produto](docs/imagens/investimentos.png) | ![Histórico de aplicações e valores de um produto](docs/imagens/investimento-detalhe.png) |

<details>
<summary><strong>Mais telas:</strong> login, categorias, administração, configurações e tema escuro</summary>

| Login | Categorias |
| --- | --- |
| ![Tela de login](docs/imagens/login.png) | ![Total do mês por categoria](docs/imagens/categorias.png) |
| **Administração** | **Configurações** |
| ![Aprovação de cadastros pelo ADMIN](docs/imagens/administracao.png) | ![Tema, ocultar valores e perfil](docs/imagens/configuracoes.png) |

**Tema escuro**

![Painel no tema escuro](docs/imagens/painel-escuro.png)

</details>

### No celular

| Painel | Lançamentos | Fatura | Posso comprar? | Investimentos |
| --- | --- | --- | --- | --- |
| ![Painel no celular](docs/imagens/celular-painel.png) | ![Lançamentos no celular](docs/imagens/celular-lancamentos.png) | ![Fatura no celular](docs/imagens/celular-fatura.png) | ![Posso comprar? no celular](docs/imagens/celular-posso-comprar.png) | ![Investimentos no celular](docs/imagens/celular-investimentos.png) |

## Como os módulos se conectam

Tudo que muda o saldo passa por **lançamentos**. As setas mostram para onde o dinheiro ou a informação vai:

```mermaid
flowchart LR
    REC[Recorrências]
    subgraph credito [Cartão de crédito]
        COM[Compras] -->|somadas| FAT[Fatura]
    end
    LAN[Lançamentos]
    CON[Contas]
    INV[Investimentos]
    PAI[Painel]

    REC -->|confirmar na conta| LAN
    REC -->|confirmar no cartão| COM
    FAT -->|pagar| LAN
    INV <-->|aplicar e resgatar| LAN
    LAN -->|soma = saldo| CON
    CON --> PAI
    FAT -->|a pagar| PAI
    REC -->|previstos| PAI
    INV -->|valor atual| PAI
```

As **categorias** classificam lançamentos, compras e recorrências. O **painel** só lê os outros módulos e não grava nada.

## Arquitetura do app

Um monólito modular num só repositório: a API em Spring Boot e o frontend em React, servido como arquivos estáticos.

```mermaid
flowchart TB
    subgraph front [Frontend: React + TypeScript]
        direction LR
        PAGES[features/<br/>telas por módulo] --> HOOKS[TanStack Query<br/>requisições e cache]
        HOOKS --> CLIENT[api/<br/>cliente HTTP e validação com Zod]
    end
    subgraph back [Backend: Spring Boot, br.com.contai]
        API[api<br/>controllers, DTOs e erros]
        APP[application<br/>casos de uso e portas]
        DOM[domain<br/>entidades e regras em Java puro]
        INFRA[infra<br/>JPA, JWT e configuração]
    end
    DB[(PostgreSQL 17)]

    CLIENT -->|JSON em /api, sessão em cookie| API
    API --> APP
    APP --> DOM
    INFRA -.->|implementa as interfaces| APP
    INFRA -.-> DOM
    INFRA -->|Spring Data JPA| DB
```

As dependências do backend apontam para dentro: `domain` não conhece nenhuma outra camada, e `api` não acessa `infra`.
Assim, as regras financeiras são testadas sem banco e sem HTTP. Cada camada se divide nos mesmos módulos:
`conta`, `categoria`, `lancamento`, `cartao`, `fatura`, `recorrencia`, `investimento`, `painel`, `usuario` e `shared`.

```
contai/
├── backend/src/main/java/br/com/contai/
│   ├── domain/        # entidades, regras e interfaces de repositório
│   ├── application/   # casos de uso
│   ├── infra/         # JPA, segurança e configuração
│   └── api/           # controllers e DTOs
├── frontend/src/
│   ├── features/      # telas, hooks e componentes de cada módulo
│   ├── api/           # cliente HTTP, rotas e esquemas compartilhados
│   ├── components/    # componentes compartilhados
│   ├── hooks/         # hooks compartilhados
│   ├── lib/           # utilitários
│   └── pages/         # telas que não são de um módulo
├── infra/             # Docker Compose, init do banco, proxy e backup
└── docs/              # ADRs, deploy, backup e imagens
```

## Banco de dados

São 11 tabelas, criadas por migrations do Flyway em `backend/src/main/resources/db/migration`. O diagrama mostra as
colunas principais:

```mermaid
erDiagram
    usuario ||--o{ token_renovacao : "tem sessões"
    usuario ||--o{ conta : possui
    usuario ||--o{ categoria : possui
    conta ||--o{ lancamento : recebe
    conta ||--o{ valor_produto : "vale, se investimento"
    conta ||--o{ cartao : "paga a fatura de"
    conta |o--o{ recorrencia : "destino em conta"
    cartao |o--o{ recorrencia : "destino em cartão"
    cartao ||--o{ compra : recebe
    cartao ||--o{ fatura : tem
    categoria |o--o{ lancamento : classifica
    categoria |o--o{ compra : classifica
    categoria |o--o{ recorrencia : classifica
    recorrencia ||--o{ recorrencia_ocorrencia : "gera por mês"
    lancamento |o--o| recorrencia_ocorrencia : confirma
    compra |o--o| recorrencia_ocorrencia : confirma
    lancamento |o--o| fatura : paga

    usuario {
        uuid id PK
        varchar email UK
        varchar nome
        varchar hash_senha
        varchar papel "USUARIO, ADMIN"
        varchar situacao "PENDENTE, APROVADO, RECUSADO, BLOQUEADO"
        int versao_token
    }
    token_renovacao {
        uuid id PK
        uuid user_id FK
        char hash_token UK "SHA-256"
        uuid familia_id
        timestamptz expira_em
        timestamptz revogado_em
    }
    conta {
        uuid id PK
        uuid user_id FK
        varchar nome
        varchar tipo "CORRENTE, POUPANCA, DINHEIRO, INVESTIMENTO"
        numeric saldo_informado
        date data_referencia
        boolean arquivada
    }
    categoria {
        uuid id PK
        uuid user_id FK
        varchar nome
        varchar tipo "RECEITA, DESPESA"
        boolean arquivada
    }
    lancamento {
        uuid id PK
        uuid user_id FK
        uuid conta_id FK
        uuid categoria_id FK "opcional"
        varchar tipo "inclui TRANSFERENCIA e PAGAMENTO_FATURA"
        numeric valor "com sinal"
        date data
        uuid transferencia_id "liga as duas linhas"
    }
    cartao {
        uuid id PK
        uuid user_id FK
        uuid conta_id FK
        varchar nome
        numeric limite "opcional"
        varchar fechamento_tipo
        varchar vencimento_tipo
        date primeira_fatura
    }
    compra {
        uuid id PK
        uuid user_id FK
        uuid cartao_id FK
        uuid categoria_id FK "opcional"
        varchar tipo "COMPRA, ESTORNO"
        numeric valor "total, com sinal"
        smallint parcelas
        date primeira_fatura
    }
    fatura {
        uuid id PK
        uuid user_id FK
        uuid cartao_id FK
        date mes_referencia
        date fechamento_ajustado
        date vencimento_ajustado
        uuid lancamento_id FK "pagamento"
    }
    recorrencia {
        uuid id PK
        uuid user_id FK
        uuid conta_id FK "conta ou cartão"
        uuid cartao_id FK "conta ou cartão"
        uuid categoria_id FK "opcional"
        varchar tipo "RECEITA, DESPESA"
        numeric valor
        varchar frequencia "MENSAL, ANUAL"
        varchar regra_tipo
    }
    recorrencia_ocorrencia {
        uuid id PK
        uuid user_id FK
        uuid recorrencia_id FK
        date mes_referencia
        uuid lancamento_id FK "se confirmada na conta"
        uuid compra_id FK "se confirmada no cartão"
        boolean pulada
    }
    valor_produto {
        uuid id PK
        uuid user_id FK
        uuid conta_id FK
        numeric valor
        date data
    }
```

- **Isolamento:** toda tabela de dados tem `user_id`, e as ligações entre elas incluem essa coluna. O próprio banco recusa, por
  exemplo, um lançamento de uma pessoa na conta de outra. O diagrama mostra a ligação com `usuario` só em três tabelas, para
  ficar legível.
- **`fatura` e `recorrencia_ocorrencia` guardam só exceções:** uma linha nasce quando a pessoa paga, confirma, pula ou ajusta
  uma data. O resto é calculado.
- **Investimento é uma `conta`** do tipo `INVESTIMENTO`, com o histórico de valores em `valor_produto`.
- **pgvector** já vem na imagem e a extensão é criada na inicialização, mas nenhuma tabela a usa ainda.

## Infraestrutura

### Produção

Tudo roda em containers numa VPS. Nenhuma porta fica aberta para a internet: o `cloudflared` abre a conexão de dentro para
fora, e a administração passa só pelo Tailscale.

```mermaid
flowchart TB
    USER([Pessoa no navegador])
    ADMIN([Administração])
    CF[Cloudflare<br/>DNS, HTTPS e rate limit]
    TS[Tailscale<br/>rede privada]

    subgraph vps [VPS com Docker Compose]
        TUNNEL[cloudflared<br/>túnel]
        NPM[Nginx Proxy Manager<br/>rotas, rate limit e headers]
        FRONT[frontend<br/>Nginx com os arquivos do React]
        API[api<br/>Spring Boot]
        PG[(PostgreSQL 17)]
        BKP[Backup diário<br/>systemd timer, 3h]
    end

    R2[(Cloudflare R2<br/>cópias criptografadas)]
    HC[Healthchecks.io<br/>alerta de falha]

    USER -->|HTTPS| CF
    CF <-->|túnel criptografado| TUNNEL
    TUNNEL --> NPM
    NPM -->|/| FRONT
    NPM -->|/api| API
    API --> PG
    ADMIN --> TS
    TS -->|SSH e painel do proxy| vps
    PG -.->|pg_dump| BKP
    BKP -->|age + rclone| R2
    BKP -->|avisa o resultado| HC
```

Três redes do Docker separam os containers: `borda` (túnel e proxy), `app` (proxy, frontend e API) e `dados` (API e banco,
sem acesso à internet).

| Peça | Papel |
| --- | --- |
| **Cloudflare Tunnel** | Única entrada pública. O HTTPS termina na Cloudflare e segue pelo túnel. |
| **Nginx Proxy Manager** | Encaminha `/` para o frontend e `/api` para a API, com rate limit e headers de segurança. |
| **frontend** | Nginx sem root que entrega a SPA. |
| **api** | Spring Boot sem root, no perfil `prod`. Aplica as migrations ao subir. |
| **postgres** | Só a API o alcança pela rede. A aplicação usa a role `financeiro_app`, nunca o superusuário. |
| **Backup** | Banco, proxy e `.env` criptografados com `age`. Cópias diárias (8 dias), semanais (29) e mensais (186), travadas contra exclusão por 7 dias. |

### CI/CD

```mermaid
flowchart LR
    PR[Pull request] --> CI[CI<br/>lint, build e testes<br/>do que mudou]
    CI --> DEV[develop]
    DEV -->|PR| MAIN[main]
    MAIN --> TEST[Testes<br/>backend e frontend]
    TEST --> BUILD[Imagens Docker<br/>com a tag do commit]
    BUILD --> GHCR[(GHCR)]
    GHCR --> DEPLOY[Deploy por SSH<br/>via Tailscale]
    DEPLOY --> VPS[VPS]
    ROLL[Rollback manual<br/>com o SHA antigo] --> DEPLOY
```

Todo merge na `main` vai para produção. Para voltar, basta rodar o deploy com o SHA de uma versão já publicada, mas isso
não desfaz migrations. Passo a passo em [docs/deploy.md](docs/deploy.md) e [docs/backup.md](docs/backup.md).

### Desenvolvimento

```mermaid
flowchart LR
    NAV([Navegador]) --> VITE[Vite<br/>localhost:5173]
    VITE -->|proxy de /api| API[Spring Boot<br/>localhost:8080]
    API --> PG[(PostgreSQL no Docker<br/>localhost:5432)]
```

## Segurança

- Login com e-mail e senha (BCrypt). Cinco erros seguidos travam aquele login por 15 minutos.
- Access token JWT de 15 minutos e refresh token com rotação, ambos em cookie `HttpOnly`, com proteção CSRF.
- Só usuários aprovados acessam dados. A situação é conferida no banco a cada requisição, então um bloqueio vale na hora.
- Recurso de outro usuário responde **404**, para não revelar que existe.

```mermaid
stateDiagram-v2
    [*] --> PENDENTE: cadastro
    PENDENTE --> APROVADO: ADMIN aprova
    PENDENTE --> RECUSADO: ADMIN recusa
    RECUSADO --> PENDENTE: pessoa pede de novo
    PENDENTE --> BLOQUEADO: ADMIN bloqueia
    APROVADO --> BLOQUEADO: ADMIN bloqueia
    RECUSADO --> BLOQUEADO: ADMIN bloqueia
    BLOQUEADO --> APROVADO: desbloqueia, se já foi aprovado
    BLOQUEADO --> PENDENTE: desbloqueia, se nunca foi aprovado
```

## Rodando localmente

### Pré-requisitos

- Docker e Docker Compose
- Java 21 (o Maven vem pelo wrapper `mvnw`)
- Node 24 LTS, a partir da 24.15 (ou 22, a partir da 22.22.2)
- Git

### 1. Ambiente e banco

```bash
git clone https://github.com/felipesora/contai.git
cd contai
cp .env.example .env.develop
```

Preencha no `.env.develop`:

| Variável | Valor |
| --- | --- |
| `POSTGRES_PASSWORD` e `DB_APP_PASSWORD` | Duas senhas diferentes |
| `DB_URL` | `jdbc:postgresql://localhost:5432/financeiro`, com a mesma porta de `DB_PORT` |
| `JWT_SECRET` | Saída de `openssl rand -base64 48` |
| `ADMIN_EMAIL` | Um e-mail fictício, como `admin@contai.local` |
| `ADMIN_INITIAL_PASSWORD` | Senha temporária, com 8 caracteres ou mais e que não seja comum |

Sem as três últimas, a API não sobe num banco novo. Depois, suba o banco e confira se ele está `healthy`:

```bash
docker compose -f infra/docker-compose.yml --env-file .env.develop up -d
docker compose -f infra/docker-compose.yml --env-file .env.develop ps
```

### 2. Backend

O perfil `dev` já é o padrão deste comando e lê o `.env.develop` da raiz sozinho.

```bash
cd backend
./mvnw spring-boot:run        # no PowerShell: .\mvnw.cmd spring-boot:run
```

- Health: http://localhost:8080/actuator/health
- Swagger UI (desligado em produção): http://localhost:8080/swagger-ui.html

### 3. Frontend

```bash
cd frontend
npm ci          # instala as versões exatas do package-lock.json
npm run dev     # http://localhost:5173
```

Entre com o usuário de desenvolvimento, já aprovado: `dev@contai.local` / `contai-dev-123`. Ele só existe no perfil `dev`.
Para ver a tela de administração, entre com o `ADMIN_EMAIL`.

### Testes e checagens

| Onde | Comando | O que faz |
| --- | --- | --- |
| `backend` | `./mvnw verify` | Testes e formatação. Precisa do Docker, porque usa um Postgres descartável |
| `backend` | `./mvnw spotless:apply` | Corrige a formatação |
| `frontend` | `npm test` | Testes com Vitest |
| `frontend` | `npm run lint` | ESLint |
| `frontend` | `npm run build` | Checagem de tipos e build |
| `frontend` | `npm run format` | Prettier |

### Banco local

Na primeira subida, `infra/init/01-init.sh` cria o database `financeiro`, a role `financeiro_app` e a extensão `vector`.
O acesso ao database é revogado de `PUBLIC` e concedido só a essa role.

> ⚠️ O script de init só roda com o volume vazio. Se alterá-lo, recrie o volume (**apaga os dados locais**):
>
> ```bash
> docker compose -f infra/docker-compose.yml --env-file .env.develop down -v
> ```

<details>
<summary>Verificando a role e o isolamento do database</summary>

Deve retornar `financeiro_app` e a versão da extensão:

```bash
docker compose -f infra/docker-compose.yml --env-file .env.develop exec postgres \
  psql -U financeiro_app -d financeiro \
  -c "select current_user, extversion from pg_extension where extname='vector';"
```

O segundo comando **deve falhar** com `permission denied`:

```bash
docker compose -f infra/docker-compose.yml --env-file .env.develop exec postgres psql -U postgres -c "CREATE ROLE intruso LOGIN PASSWORD 'x';"
docker compose -f infra/docker-compose.yml --env-file .env.develop exec postgres psql -U intruso -d financeiro -c "select 1;"
docker compose -f infra/docker-compose.yml --env-file .env.develop exec postgres psql -U postgres -c "DROP ROLE intruso;"
```

</details>

## Fluxo de contribuição

- Branches a partir da `develop`: `feat/`, `fix/`, `chore/`, `docs/`
- Commits no padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br)
- PR para a `develop` com 1 aprovação

## Documentação

- [Decisões de arquitetura (ADRs)](docs/adr/README.md)
- [Deploy e rollback](docs/deploy.md)
- [Backup e restauração](docs/backup.md)
- [Configuração do proxy](infra/npm/README.md)
- [Backend: pacotes, erros e perfis](backend/README.md)

## Licença

[MIT](LICENSE)
