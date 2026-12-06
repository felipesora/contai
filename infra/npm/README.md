# Nginx Proxy Manager — configuração do painel (issue #33)

O NPM guarda os proxy hosts no próprio volume (`npm_data`), não em arquivo do repositório.
Por isso esta parte é manual, feita uma vez no painel `http://<IP-tailscale>:81`.

## 1. Primeiro acesso
Login padrão `admin@example.com` / `changeme` — o NPM obriga a trocar na hora. Use senha forte.

## 2. Proxy host `fa-dev.com.br`
- **Details**: domínio `fa-dev.com.br`, scheme `http`, forward `frontend`, porta `8080`.
  Marcar *Block Common Exploits*. **Não** pedir certificado (HTTPS termina na Cloudflare, ADR 0016).
- **Custom locations**:
  - `/actuator/health` → `http` `api` `8080`
  - Não criar `/actuator` genérico: o resto do Actuator fica sem rota (cai no frontend).
- **Advanced** (cola o bloco abaixo):

```nginx
# IP real do cliente: a Cloudflare manda no CF-Connecting-IP (o http_top.conf define em quem confiar)
real_ip_header CF-Connecting-IP;

# Rate limit (zonas definidas em infra/npm/http_top.conf)
limit_req zone=contai_geral burst=40 nodelay;

location /api/ {
    limit_req zone=contai_api burst=20 nodelay;
    proxy_pass http://api:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_set_header X-Forwarded-Proto https;
}

# Headers de segurança
add_header X-Content-Type-Options "nosniff" always;
add_header X-Frame-Options "DENY" always;
add_header Referrer-Policy "strict-origin-when-cross-origin" always;
add_header Permissions-Policy "camera=(), microphone=(), geolocation=()" always;
```

> `/api/` fica no Advanced (e não em Custom locations) para receber a zona de rate limit mais restrita.
> HSTS fica ligado na Cloudflare (borda), não aqui.

## 3. Cloudflare Tunnel
Zero Trust → Networks → Tunnels → criar túnel (tipo cloudflared) → copiar o token para
`CLOUDFLARE_TUNNEL_TOKEN` no `.env` da VPS. Public hostname: `fa-dev.com.br` → `HTTP` → `npm:80`.

## 4. Verificação
```bash
sudo ss -tulpn | grep -E ':(80|443|5432|8080|81)\b'   # só 81 no IP 100.x do Tailscale
curl -m 5 http://<IP-publico-da-VPS>                  # deve dar timeout
curl -s https://fa-dev.com.br/actuator/health         # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' https://fa-dev.com.br/actuator/env   # não pode ser JSON do Actuator
```
