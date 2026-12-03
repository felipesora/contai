# 0007 — Cloudflare + Nginx Proxy Manager na borda, Tailscale na administração

**Status:** Substituída por [0016](0016-cloudflare-tunnel-na-borda.md) · 2026-12-01

## Contexto
O app é público (qualquer pessoa pode solicitar acesso), mas a VPS precisa expor o mínimo possível.
A administração (SSH, painéis, banco) é feita por uma pessoa.

## Decisão
- **Cloudflare** cuida do DNS com proxy ligado (esconde o IP, protege contra DDoS), em SSL Full (strict).
- O firewall da VPS libera 80 e 443 **só para as faixas de IP da Cloudflare**.
- **Nginx Proxy Manager** é a única porta de entrada: HTTPS com Let's Encrypt por DNS challenge,
  headers de segurança, rate limit, roteia `/` para o frontend e `/api` para o Quarkus.
  API e banco não publicam portas.
- **Tailscale** é o único caminho para SSH, painel do NPM (:81), banco e Uptime Kuma.

## Alternativas consideradas
- Caddy: HTTPS automático com menos peças; fica como opção de migração futura. NPM foi escolhido
  pela interface web (sugestão do supervisor).
- Cloudflare Access/Tunnel: descartados, porque o app precisa ser público para receber solicitações.

## Consequências
- (+) Ninguém acessa a VPS diretamente; a superfície exposta é só o proxy.
- (−) O proxy não protege a API: isso cabe à autenticação, à aprovação de acesso e ao filtro por `user_id`.
- (−) A configuração do NPM vive no volume dele, que precisa entrar no backup.
