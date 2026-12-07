# Deploy e rollback (issue #34, ADR 0012)

## Como funciona
Merge na `main` → `.github/workflows/deploy.yml`:
1. Roda os testes do backend e do frontend.
2. Constrói as imagens e publica no GHCR com a tag do SHA do commit:
   `ghcr.io/felipesora/contai-api:<sha>` e `ghcr.io/felipesora/contai-frontend:<sha>`.
3. Entra na VPS pelo Tailscale (usuário `deploy`), faz `git checkout <sha>` em `/opt/contai`
   e roda `docker compose pull && up -d` com `IMAGE_TAG=<sha>`.
4. Limpa imagens locais sem uso há mais de 7 dias.

O `git checkout <sha>` mantém o compose, o `http_top.conf` e o script de init na mesma versão das imagens.

## Rollback
1. Descubra o SHA da versão anterior: aba **Actions → Deploy**, no run que estava funcionando
   (ou `git log --first-parent main`). Precisa ser o SHA **completo**, de 40 caracteres.
2. **Actions → Deploy → Run workflow**, branch `main`, cole o SHA e rode.

Esse caminho pula testes e build: só faz deploy de uma imagem que já existe no GHCR.
Leva menos de um minuto.

Rollback de **schema de banco** não acontece sozinho: o Flyway só aplica migrations para frente.
Se a versão nova trouxe uma migration, voltar a versão do app não desfaz a mudança no banco.

## Configuração (uma vez)

### VPS
```bash
# Usuário só para o deploy. Grupo docker = poder de root: a chave dele fica só no environment production
sudo adduser --disabled-password --gecos "" deploy
sudo usermod -aG docker deploy

# Pasta compartilhada do projeto
sudo groupadd contai
sudo usermod -aG contai deploy
sudo usermod -aG contai <seu-usuario>
sudo mkdir /opt/contai && sudo chown deploy:contai /opt/contai && sudo chmod 2770 /opt/contai
sudo -u deploy git clone https://github.com/felipesora/contai.git /opt/contai

# .env de produção (permissão 640: dono lê e escreve, grupo contai só lê)
sudo cp ~/contai/.env /opt/contai/.env
sudo chown deploy:contai /opt/contai/.env && sudo chmod 640 /opt/contai/.env

# Chave SSH do deploy (gerada no seu computador, ver abaixo): só a pública vai para a VPS
sudo -u deploy mkdir -p -m 700 /home/deploy/.ssh
sudo -u deploy tee /home/deploy/.ssh/authorized_keys < id_deploy.pub
sudo chmod 600 /home/deploy/.ssh/authorized_keys
```

### Chave SSH (no seu computador)
```bash
ssh-keygen -t ed25519 -N "" -C "github-actions-deploy" -f id_deploy
ssh-keyscan -t ed25519 <IP-tailscale-da-VPS>     # saída vai no secret DEPLOY_KNOWN_HOSTS
```
Depois de cadastrar os secrets, apague `id_deploy` do seu computador.

### Tailscale
- Admin console → **Settings → OAuth clients** → novo client com escopo de escrita em
  **Auth Keys** e tag `tag:ci`.
- A ACL já permite `tag:ci` → porta 22 de `tag:server` (ADR 0016).

### GitHub
- **Settings → Environments → New environment** `production`
  - *Deployment branches*: só `main`
  - Secrets:
    | Secret | Valor |
    |---|---|
    | `TS_OAUTH_CLIENT_ID` | client ID do OAuth client do Tailscale |
    | `TS_OAUTH_SECRET` | secret do OAuth client |
    | `DEPLOY_SSH_KEY` | conteúdo de `id_deploy` (chave privada) |
    | `DEPLOY_KNOWN_HOSTS` | saída do `ssh-keyscan` |
    | `DEPLOY_HOST` | IP da VPS no Tailscale |
- Depois do primeiro deploy: **Packages** → `contai-api` e `contai-frontend` → *Package settings* →
  conferir que estão **públicos** (a VPS baixa sem login).
