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

## ADMIN (ADR 0021)

O ADMIN criado na inicialização (`ADMIN_EMAIL`) é descartável, como o `root` da VPS: ele só promove
a conta pessoal e depois fica bloqueado. Por isso `ADMIN_EMAIL` é um e-mail fictício, nunca o pessoal.

### Primeiro acesso
1. Com `ADMIN_EMAIL` e `ADMIN_INITIAL_PASSWORD` no `/opt/contai/.env`, suba a API: ela cria o ADMIN inicial.
2. Entre com o ADMIN inicial, troque a senha e guarde a nova no gerenciador de senhas.
3. Cadastre a conta pessoal pela tela, aprove e use **Tornar admin**.
4. Entre com a conta pessoal e **bloqueie** o ADMIN inicial.

O ADMIN inicial bloqueado continua com papel ADMIN, então a API não cria outro ao reiniciar.

### Recuperar o acesso
Se o único ADMIN ativo esquecer a senha, desbloqueie o ADMIN inicial direto no banco e use-o para
gerar uma senha temporária para a conta pessoal. Precisa da senha do ADMIN inicial guardada no
gerenciador de senhas.

```bash
# Confira quem é ADMIN e em que situação está
docker exec contai-prod-postgres-1 sh -c 'psql -U "$POSTGRES_USER" -d "$DB_NAME" -c "SELECT email, situacao FROM usuario WHERE papel = '\''ADMIN'\''"'

# Desbloqueie o ADMIN inicial (troque o e-mail) e zere um eventual travamento por erros de senha
docker exec -i contai-prod-postgres-1 sh -c 'psql -U "$POSTGRES_USER" -d "$DB_NAME"' <<'SQL'
UPDATE usuario
SET situacao = 'APROVADO', tentativas_falhas = 0, bloqueado_ate = NULL
WHERE email = 'email-do-admin-inicial@exemplo.local' AND papel = 'ADMIN' AND situacao = 'BLOQUEADO';
SQL
```

O `UPDATE` deve responder `UPDATE 1`. Depois:
1. Entre com o ADMIN inicial e gere uma **senha temporária** para a conta pessoal.
2. Entre com a conta pessoal usando a senha temporária e troque a senha.
3. Com a conta pessoal, bloqueie o ADMIN inicial de novo.

Não precisa reiniciar a API: a situação é lida do banco a cada requisição.
