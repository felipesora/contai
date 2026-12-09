# 0018 — Login com Google ou e-mail e senha, sessão com JWT + refresh token e aprovação no próprio usuário

**Status:** Aceita · 2026-12-09 · Substitui a [0008](0008-login-google-jwt-em-cookie.md) e a [0009](0009-acesso-por-solicitacao-aprovada.md) · Nomes de tabela, coluna e valores ajustados pela [0019](0019-nomes-em-portugues.md)

## Contexto
A 0008 previa só login com Google pelo fluxo Authorization Code no backend e nenhuma senha guardada.
A 0009 previa uma tabela de solicitações separada, protegida por Turnstile. Ao detalhar a etapa de
usuários, mudamos três coisas: queremos aceitar também e-mail e senha (nem todo mundo quer usar Google),
o app não envia e-mail, e a aprovação fica mais simples como um status do próprio usuário.
Como produção é pública e todo merge na `main` é publicado, usuários são a primeira etapa da v1:
nenhum dado financeiro vai ao ar antes da autenticação.

## Decisão

**Login.** Duas formas, entregues nessa ordem:
1. Google: o React usa o Google Identity Services, recebe um ID token e envia para `POST /api/auth/google`.
   O backend valida assinatura (chaves públicas do Google, RS256), `iss`, `aud` = client ID, expiração
   e `email_verified = true`. Token sem e-mail verificado é recusado.
2. E-mail e senha: hash com `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt hoje).
   Senha de 10 caracteres a 72 bytes em UTF-8. Erro sempre "E-mail ou senha inválidos"; e-mail inexistente
   compara com um hash falso. 5 erros seguidos bloqueiam o login por senha por 15 minutos.
   Rate limit da Cloudflare em `/api/auth/login` e `/api/auth/cadastro`.

Todas as rotas de autenticação ficam em `/api/auth/*`. E-mail é guardado em minúsculas.

**Sessão.** Os dois logins terminam igual:
- Access token: JWT HS256 (`JWT_SECRET`, ≥ 32 bytes aleatórios por ambiente), 15 minutos, claims
  `sub` (id do usuário), `iat`, `exp` e `ver` (`tokenVersion`). Cookie `access_token`, `HttpOnly`, `Secure`,
  `SameSite=Lax`, `Path=/api`.
- Refresh token: valor opaco de 256 bits, só o SHA-256 no banco (`refresh_tokens`). Validade de 7 dias
  desde a última renovação e 30 dias desde o login. Cookie `refresh_token`, `HttpOnly`, `Secure`,
  `SameSite=Strict`, `Path=/api/auth`.
- Rotação em `POST /api/auth/refresh`, com revogação atômica. Tokens do mesmo login formam uma família;
  reuso de token revogado revoga a família, exceto se ele foi substituído há menos de 30 segundos
  (várias abas renovando juntas), caso em que só responde 401.
- `POST /api/auth/logout` revoga a família. Trocar senha, gerar senha temporária, bloquear e unir contas
  incrementam o `tokenVersion` e revogam todos os refresh tokens do usuário.
- A cada requisição, o filtro carrega o usuário e exige `status = APPROVED` e `ver = tokenVersion`.
  A role vem do banco, nunca do token.
- CSRF com `CookieCsrfTokenRepository` na configuração para SPA; o React manda `X-XSRF-TOKEN`.

**Aprovação.** O status fica no próprio usuário: `PENDING`, `APPROVED`, `REJECTED`, `BLOCKED`.
Fora de `/api/auth`, tudo exige `APPROVED`. O primeiro ADMIN vem da variável `ADMIN_EMAIL`,
promovido **só** no login com Google com e-mail verificado; cadastro com senha nunca promove a ADMIN.

| De | Para | Quem | Como |
|---|---|---|---|
| (novo) | `PENDING` | sistema | primeiro login com Google ou cadastro |
| `PENDING` | `APPROVED` | ADMIN | aprovar |
| `PENDING` | `REJECTED` | ADMIN | rejeitar |
| `REJECTED` | `PENDING` | o próprio usuário | `POST /api/auth/solicitar-acesso`, ação explícita na tela de recusa |
| `PENDING`, `APPROVED`, `REJECTED` | `BLOCKED` | ADMIN | bloquear |
| `BLOCKED` | `APPROVED` | ADMIN | desbloquear |

- `REJECTED` entra normalmente e `GET /api/auth/me` mostra o status, para o frontend exibir a recusa e o botão
  de pedir de novo. Voltar a `PENDING` exige o clique; entrar de novo não basta.
- `BLOCKED` não abre sessão: o login responde 403 "Acesso bloqueado" e nenhum token é emitido.
  Bloquear incrementa o `tokenVersion` e revoga os refresh tokens, então quem está logado cai na hora.
- Quem pede acesso repetidamente depois de recusado é bloqueado pelo ADMIN; bloqueio não tem volta pelo usuário.
- O ADMIN não pode bloquear nem rejeitar a si mesmo, para não ficar sem administrador.
- Transição fora da tabela lança `RegraDeNegocioException` (422).

**Contas com o mesmo e-mail.** Login com Google num e-mail que já tem conta com senha une as contas,
apaga a senha e derruba as sessões antigas; a conta mantém o status. Cadastro com senha num e-mail que já
tem conta Google é recusado. Na aprovação, o ADMIN vê como a conta foi criada.

**Esqueci minha senha.** Sem envio de e-mail: o ADMIN gera uma senha temporária aleatória, mostrada uma vez.
Com `senhaTemporaria = true`, só `POST /api/auth/trocar-senha`, `GET /api/auth/me` e logout funcionam.

## Alternativas consideradas
- Só Google (0008): mais simples e sem senha guardada, mas exclui quem não quer usar Google.
- Authorization Code no backend (0008): mais redirecionamentos e estado; o ID token pelo Google Identity
  Services basta para uma SPA no mesmo domínio da API.
- Tabela de solicitações separada (0009): um estado a mais para sincronizar; o status no usuário resolve.
- Turnstile no cadastro (0009): trocado por rate limit da Cloudflare, sem dependência no frontend.
- JWT longo sem refresh: menos código, mas um token roubado vale por muito tempo.
- Envio de e-mail para verificar conta e recuperar senha: fica para depois; exige provedor de e-mail.

## Consequências
- (+) Um usuário bloqueado ou com senha trocada perde o acesso na hora, mesmo com JWT válido.
- (+) Refresh token roubado é detectado no reuso.
- (−) Guardamos hashes de senha: vazamento do banco expõe hashes (BCrypt torna a quebra lenta).
- (−) Sem envio de e-mail, o cadastro com senha não prova posse do e-mail; mitigado pela aprovação
  manual e pela união com o Google.
- (−) O cadastro revela se um e-mail já tem conta Google. Aceito.
- (−) Qualquer pessoa consegue travar por 15 minutos o login por senha de outra. Aceito: poucos usuários
  e o Google como alternativa.
- (−) Um recusado pode reabrir o pedido quantas vezes quiser; o ADMIN resolve bloqueando.
- (−) Uma consulta ao banco por requisição para checar status e `tokenVersion`.
- O isolamento por `user_id` (0010) continua valendo: autenticação não substitui o filtro por usuário.
