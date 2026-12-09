# 0009 — Acesso por solicitação aprovada pelo ADMIN

**Status:** Substituída por [0018](0018-autenticacao-google-senha-e-aprovacao.md) · 2026-12-01

## Contexto
O app fica público na internet, mas não é um produto aberto: só pessoas aprovadas devem usá-lo.
A primeira ideia foi uma lista fixa de e-mails permitidos (`email_permitido`), que exigia
alterar o banco para cada pessoa nova.

## Decisão
- Qualquer pessoa entra com o Google e envia uma solicitação de acesso (nome e e-mail pré-preenchidos),
  protegida por Cloudflare Turnstile e rate limit.
- A solicitação fica `PENDENTE` até o ADMIN aprovar ou recusar numa tela própria.
- Usuário sem solicitação aprovada não acessa **nenhum** endpoint de dados (com teste automatizado).
- Ao aprovar, o usuário é criado com as categorias padrão. Desativar um usuário revoga seus refresh tokens.

## Alternativas consideradas
- Lista `email_permitido`: substituída por esta decisão.
- Cadastro aberto: inadequado para dados financeiros de um app pessoal.
- Cloudflare Access: bloquearia quem ainda não pediu acesso.

## Consequências
- (+) Adicionar alguém não exige mexer no banco nem fazer deploy.
- (−) Endpoint público de solicitação vira alvo de spam; mitigado com Turnstile e rate limit.
