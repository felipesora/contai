# 0018 — Login com e-mail e senha, sessão com JWT + refresh token e aprovação no próprio usuário

**Status:** Aceita · 2026-12-10 · Substitui a [0008](0008-login-google-jwt-em-cookie.md) e a [0009](0009-acesso-por-solicitacao-aprovada.md) · Nomes seguem a [0019](0019-nomes-em-portugues.md) · Tamanho mínimo da senha alterado pela [0029](0029-senha-de-8-caracteres-e-lista-de-comuns.md)

## Contexto
A 0008 previa só login com Google e nenhuma senha guardada; a 0009, uma tabela de solicitações separada,
protegida por Turnstile. Ao detalhar a etapa de usuários, decidimos que a v1 tem só login por e-mail e senha,
sem envio de e-mail, e que a aprovação é um status do próprio usuário. O login com Google fica para depois da v1.
Como produção é pública e todo merge na `main` é publicado, usuários são a primeira etapa da v1:
nenhum dado financeiro vai ao ar antes da autenticação.

## Decisão

**Cadastro e login.** Todas as rotas de autenticação ficam em `/api/auth/*`.
- Cadastro (`POST /api/auth/cadastro`): nome, e-mail e senha. A conta nasce `PENDENTE`.
  E-mail guardado em minúsculas. Cadastro num e-mail que já tem conta é recusado.
- Senha: de 10 caracteres a 72 bytes em UTF-8 (o BCrypt ignora o que passa de 72 bytes). Hash com
  `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt hoje; troca de algoritmo sem
  invalidar senhas antigas). `hash_senha` é obrigatório.
- Login (`POST /api/auth/login`): erro sempre "E-mail ou senha inválidos". E-mail inexistente compara
  com um hash falso, para o tempo de resposta não revelar se a conta existe.
- Travamento: 5 erros seguidos travam o login daquele e-mail por 15 minutos (`tentativas_falhas`,
  `bloqueado_ate`); um login certo zera o contador. O ADMIN pode liberar antes do prazo.
- Rate limit da Cloudflare em `/api/auth/login` e `/api/auth/cadastro`.

**Sessão.**
- Access token: JWT HS256 (`JWT_SECRET`, ≥ 32 bytes aleatórios por ambiente), 15 minutos, claims
  `sub` (id do usuário), `iat`, `exp` e `ver` (`versao_token`). Cookie `access_token`, `HttpOnly`, `Secure`,
  `SameSite=Lax`, `Path=/api`.
- Refresh token: valor opaco de 256 bits, só o SHA-256 no banco (`token_renovacao`). Validade de 7 dias
  desde a última renovação e 30 dias desde o login. Cookie `refresh_token`, `HttpOnly`, `Secure`,
  `SameSite=Strict`, `Path=/api/auth`.
- Rotação em `POST /api/auth/refresh`, com revogação atômica. Tokens do mesmo login formam uma família;
  reuso de token revogado revoga a família, exceto se ele foi substituído há menos de 30 segundos
  (várias abas renovando juntas), caso em que só responde 401.
- `POST /api/auth/logout` revoga a família. Trocar senha, gerar senha temporária e bloquear
  incrementam o `versao_token` e revogam todos os refresh tokens do usuário.
- A cada requisição, o filtro carrega o usuário e exige `situacao = APROVADO` e `ver = versao_token`.
  O papel vem do banco, nunca do token.
- CSRF com `CookieCsrfTokenRepository` na configuração para SPA; o React manda `X-XSRF-TOKEN`.

**Aprovação.** A situação fica no próprio usuário: `PENDENTE`, `APROVADO`, `RECUSADO`, `BLOQUEADO`.
Fora de `/api/auth`, tudo exige `APROVADO`.

| De | Para | Quem | Como |
|---|---|---|---|
| (novo) | `PENDENTE` | o próprio usuário | cadastro |
| `PENDENTE` | `APROVADO` | ADMIN | aprovar |
| `PENDENTE` | `RECUSADO` | ADMIN | recusar |
| `RECUSADO` | `PENDENTE` | o próprio usuário | `POST /api/auth/solicitar-acesso`, ação explícita na tela de recusa |
| `PENDENTE`, `APROVADO`, `RECUSADO` | `BLOQUEADO` | ADMIN | bloquear |
| `BLOQUEADO` | `APROVADO`, se já foi aprovado; senão `PENDENTE` | ADMIN | desbloquear |

- `PENDENTE` e `RECUSADO` entram e `GET /api/auth/me` mostra a situação, para o frontend exibir a tela
  de espera ou a de recusa. Voltar de `RECUSADO` para `PENDENTE` exige o clique.
- `BLOQUEADO` não abre sessão: o login responde 403 "Acesso bloqueado", sem tokens.
- O ADMIN não pode bloquear nem recusar a si mesmo.
- Desbloquear não pula a aprovação: volta a `APROVADO` só quem já tinha sido aprovado (`aprovado_em`
  preenchido); quem foi bloqueado antes de ser aprovado volta a `PENDENTE` e precisa ser aprovado.
  Por isso desbloquear não altera `aprovado_em` nem `aprovado_por`, e o primeiro ADMIN nasce com
  `aprovado_em` preenchido.
- Transição fora da tabela lança `RegraDeNegocioException` (422).
- "Desbloquear" muda a situação `BLOQUEADO`; "liberar login" zera o travamento por erros de senha.
  São ações diferentes, com endpoints diferentes.

**E-mail não verificado.** Sem envio de e-mail, nada prova que a pessoa é dona do e-mail cadastrado.
A aprovação é a única barreira: antes de aprovar, o ADMIN confirma com a pessoa, por fora do sistema,
que foi ela quem se cadastrou.

**Primeiro ADMIN.** Na inicialização, se não existe nenhum ADMIN, o backend cria um com `ADMIN_EMAIL` e
`ADMIN_INITIAL_PASSWORD`, `APROVADO` e com `senha_temporaria = true`.
- Se não existe ADMIN e as variáveis estão vazias, a aplicação não sobe: ninguém conseguiria aprovar cadastros.
- Se o `ADMIN_EMAIL` já pertence a um usuário que não é ADMIN, a aplicação não sobe e registra o motivo no log,
  em vez de promover essa conta (alguém pode ter se cadastrado com esse e-mail).
- Depois do primeiro login e da troca de senha, a `ADMIN_INITIAL_PASSWORD` pode ser apagada do `.env`.
- Cadastro pela tela nunca cria ADMIN.

**Esqueci minha senha.** O ADMIN gera uma senha temporária aleatória, mostrada uma única vez e guardada
só como hash, e passa para a pessoa por fora do sistema. Com `senha_temporaria = true`, só
`POST /api/auth/trocar-senha`, `GET /api/auth/me` e logout funcionam até a troca.

## Alternativas consideradas
- Login com Google na v1 (0008 e a primeira versão desta ADR): prova a posse do e-mail, mas fica para
  depois da v1. Quando entrar, precisa de ADR própria: coluna `google_sub`, validação de `iss`, `aud` e
  `email_verified`, e regra de união com contas criadas por senha.
- Tabela de solicitações separada (0009): um estado a mais para sincronizar; a situação no usuário resolve.
- Turnstile no cadastro (0009): trocado por rate limit da Cloudflare, sem dependência no frontend.
- Primeiro ADMIN por migration ou SQL manual: exigiria colocar um hash de senha no repositório ou acessar
  o banco de produção na mão.
- JWT longo sem refresh: menos código, mas um token roubado vale por muito tempo.
- Envio de e-mail para verificar conta e recuperar senha: fica para depois; exige provedor de e-mail.

## Consequências
- (+) Um usuário bloqueado ou com senha trocada perde o acesso na hora, mesmo com JWT válido.
- (+) Refresh token roubado é detectado no reuso.
- (−) Guardamos hashes de senha: vazamento do banco expõe hashes (BCrypt torna a quebra lenta).
- (−) O cadastro não prova posse do e-mail; mitigado pela confirmação do ADMIN antes de aprovar.
- (−) O cadastro revela se um e-mail já tem conta. Aceito: sem envio de e-mail, uma resposta genérica
  deixaria a pessoa sem saber se a conta foi criada.
- (−) Qualquer pessoa consegue travar por 15 minutos o login de outra errando a senha. Aceito: poucos
  usuários, e o ADMIN pode liberar antes.
- (−) Esqueceu a senha, depende do ADMIN responder.
- (−) Um recusado pode reabrir o pedido quantas vezes quiser; o ADMIN resolve bloqueando.
- (−) Uma consulta ao banco por requisição para checar situação e `versao_token`.
- O isolamento por `user_id` (0010) continua valendo: autenticação não substitui o filtro por usuário.
