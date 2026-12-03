# 0016 — Cloudflare Tunnel na borda, sem portas públicas na VPS

**Status:** Aceita · 2026-12-03 · Substitui a [0007](0007-borda-cloudflare-npm-tailscale.md)

## Contexto
A 0007 liberava 80/443 no UFW só para as faixas de IP da Cloudflare. Isso não protege o que parece:
o Docker escreve as próprias regras no iptables e ignora o UFW em portas publicadas, então o
Nginx Proxy Manager ficaria exposto a qualquer IP. Além disso, a 0007 descartou o Tunnel por confundi-lo
com o Cloudflare Access: o Tunnel é só o caminho do tráfego e não restringe quem acessa o app.

## Decisão
- **Cloudflare Tunnel**: um container `cloudflared` na VPS abre a conexão de dentro para fora.
  O hostname público aponta para `http://npm:80` pela rede interna do Docker; o túnel cria o
  registro DNS com proxy ligado.
- **HTTPS termina na Cloudflare** (certificado de borda, Always Use HTTPS, HSTS). Entre a Cloudflare
  e a VPS o tráfego vai criptografado pelo túnel. Sem Let's Encrypt nem token de API de DNS na VPS.
- **Nginx Proxy Manager** continua como proxy interno: roteia `/` para o frontend e `/api` para o
  Quarkus, rate limit e headers. Nenhum serviço publica portas para a internet.
- **UFW** nega toda entrada exceto a interface `tailscale0` e 41641/udp. Não há 22, 80 ou 443 abertas.
- **Tailscale** segue como único caminho de administração. ACL (grants): dispositivos do Felipe
  acessam 22, 81 e 3001 da VPS (`tag:server`); o CI (`tag:ci`) acessa só a 22.
- **Sem Cloudflare Access**: o app é público; quem limita o uso é a aprovação do ADMIN (0009).

## Alternativas consideradas
- Manter a 0007 (80/443 para IPs da Cloudflare): o Docker contorna o UFW; exigiria regras em
  `DOCKER-USER` mantidas à mão.
- `cloudflared` roteando direto para frontend e Quarkus, sem NPM: menos uma peça, mas perde o painel
  e o rate limit no proxy. Fica como simplificação futura, junto com Caddy.

## Consequências
- (+) Zero portas públicas; o IP da VPS não precisa ser conhecido por ninguém.
- (+) Sem gestão de certificado nem segredo de DNS na VPS.
- (−) Dependência total da Cloudflare: se o túnel cair, o app sai do ar.
- (−) O token do túnel é segredo novo: vai no `.env` (e no `.env.example` vazio) e entra no backup.
- (−) O IP real do cliente chega no header `CF-Connecting-IP`; o rate limit do NPM precisa usá-lo,
  senão todos os pedidos parecem vir do `cloudflared`.
