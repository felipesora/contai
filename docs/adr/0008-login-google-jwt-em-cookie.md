# 0008 — Login com Google e JWT em cookie HttpOnly

**Status:** Substituída por [0018](0018-autenticacao-google-senha-e-aprovacao.md) · 2026-12-01

## Contexto
O app é multiusuário e guarda dados financeiros. Não queremos armazenar senhas, e o acesso precisa
poder ser revogado (logout, celular perdido).

## Decisão
- Login com Google (OIDC, Authorization Code). O usuário é identificado pelo `sub` do Google.
- Access token JWT de 15 minutos e refresh token de 30 dias, salvo só como hash no banco.
- Ambos em cookie `HttpOnly`, `Secure`, `SameSite`; nunca no `localStorage`.
- `/auth/refresh` rotaciona o refresh token. Logout ou revogação apaga o refresh token.
- Endpoints que alteram dados têm proteção contra CSRF.

## Alternativas consideradas
- Sessão no servidor: revoga na hora, mas exige estado; fica como opção futura.
- Token no `localStorage`: exposto a XSS.

## Consequências
- (+) Nenhuma senha armazenada pelo app.
- (−) Um acesso revogado ainda dura até 15 minutos (validade do access token).
- JWT é **autenticação**. Quem garante que cada um vê só o seu é o filtro por `user_id` (ADR 0010).
