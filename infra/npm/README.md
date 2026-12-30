# Nginx Proxy Manager — configuração do painel (issue #33)

O NPM guarda os proxy hosts no próprio volume (`npm_data`), não em arquivo do repositório.
Por isso esta parte é manual, feita uma vez no painel.

O painel só escuta no `127.0.0.1` da VPS. Para abrir, com o Tailscale ligado, rode no seu computador:

```bash
ssh -L 8181:127.0.0.1:81 <seu-usuario>@<IP-tailscale-da-VPS>
```

Deixe o terminal aberto e acesse `http://localhost:8181`.

## 1. Primeiro acesso
O NPM pede para criar o usuário administrador no primeiro acesso (nome, e-mail e senha). Use senha forte.

## 2. Proxy host `contai.fa-dev.com.br`
- **Details**: domínio `contai.fa-dev.com.br`, scheme `http`, forward `frontend`, porta `8080`.
  Marcar *Block Common Exploits*. **Não** pedir certificado (HTTPS termina na Cloudflare, ADR 0016).
  O NPM exige esses campos, mas quem roteia de fato é a `location /` do Advanced.
- **Custom locations**: nenhuma. Todas as rotas ficam no Advanced.
- **Advanced** (engrenagem do topo do modal, não a de uma custom location):

```nginx
# IP real do cliente: a Cloudflare manda no CF-Connecting-IP (o http_top.conf define em quem confiar)
real_ip_header CF-Connecting-IP;

# Rate limit geral (zonas definidas em infra/npm/http_top.conf)
limit_req zone=contai_geral burst=40 nodelay;

# Headers de segurança: valem para as locations abaixo, que não têm add_header próprio
add_header X-Content-Type-Options "nosniff" always;
add_header X-Frame-Options "DENY" always;
add_header Referrer-Policy "strict-origin-when-cross-origin" always;
add_header Permissions-Policy "camera=(), microphone=(), geolocation=()" always;

proxy_set_header Host $host;
proxy_set_header X-Real-IP $remote_addr;
proxy_set_header X-Forwarded-For $remote_addr;
proxy_set_header X-Forwarded-Proto https;

# Frontend (substitui a location / padrão do NPM)
location / {
    proxy_pass http://frontend:8080;
}

# API, com rate limit mais restrito
location /api/ {
    limit_req zone=contai_api burst=20 nodelay;
    proxy_pass http://api:8080;
}

# Só o health do Actuator; o resto do /actuator cai no frontend
location = /actuator/health {
    proxy_pass http://api:8080;
}
```

> **Por que uma `location /` própria?** No nginx, um `add_header` do nível server só vale nas locations
> que não têm nenhum `add_header` próprio. A `location /` que o NPM gera inclui o `proxy.conf` dele,
> que tem `add_header X-Served-By`, e isso descartava os headers de segurança. Quando o Advanced tem
> uma `location /`, o NPM não gera a dele. Custom locations do painel têm o mesmo problema; por isso
> nenhuma é usada.

## 3. Cloudflare Tunnel
Zero Trust → Networks → Tunnels → criar túnel (tipo cloudflared) → copiar o token para
`CLOUDFLARE_TUNNEL_TOKEN` no `.env` da VPS. Public hostname: `contai.fa-dev.com.br` (subdomínio `contai`) → `http://npm:80`.

## 4. Verificação
```bash
sudo ss -tulpn | grep -E ':(80|443|5432|8080|81)\b'   # só 81, em 127.0.0.1
curl -m 5 http://<IP-publico-da-VPS>                  # rodar FORA da VPS: não pode conectar
curl -s https://contai.fa-dev.com.br/actuator/health         # {"status":"UP"}
curl -s https://contai.fa-dev.com.br/actuator/env | head -c 150   # tem que ser HTML do frontend, nunca JSON do Actuator
curl -sI https://contai.fa-dev.com.br | grep -iE 'x-frame|x-served'   # x-frame-options sim, x-served-by não
```
