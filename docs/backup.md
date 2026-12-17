# Backup e restauração (ADR 0013 e 0023)

## Como funciona
Todo dia às 3h (horário de São Paulo), o `contai-backup.timer` da VPS roda `infra/backup/backup.sh`, que:
1. Copia o banco (`pg_dump`), os dados do Nginx Proxy Manager e o `.env` de produção.
2. Criptografa cada cópia com `age`, usando a chave pública `infra/backup/chave-publica.txt`.
3. Envia para o bucket `contai-backups` do Cloudflare R2.
4. Avisa o Healthchecks.io. Sem aviso, ou com aviso de falha, ele manda e-mail.

A chave secreta **nunca** fica na VPS nem no repositório: está no gerenciador de senhas e numa segunda cópia
fora do PC. Sem ela, nenhum backup abre.

| Pasta no R2 | Quando recebe | Guarda por |
|---|---|---|
| `diario/` | todo dia | 8 dias |
| `semanal/` | domingo | 29 dias |
| `mensal/` | dia 1º | 186 dias |

## Configuração (uma vez)

### Cloudflare R2 (bucket `contai-backups` → Settings)
- **Object lifecycle rules**, uma por pasta: apagar `diario/` após 8 dias, `semanal/` após 29, `mensal/` após 186.
- **Bucket lock rules**: uma regra para o bucket todo, retenção de 7 dias. Nem quem tiver a chave da VPS apaga
  ou sobrescreve as cópias dos últimos 7 dias.

### Healthchecks.io
Um check com agendamento Cron `0 3 * * *`, fuso `America/Sao_Paulo` e tolerância (grace) de 1 hora.

### VPS
O `age` do Ubuntu 24.04 (1.1.1) não aceita a nossa chave, que é pós-quântica (`age1pq1...`) e pede a versão
1.3 ou mais nova. Por isso ele é instalado do GitHub.

```bash
sudo apt update && sudo apt install -y rclone

cd /tmp
curl -fsSLO https://github.com/FiloSottile/age/releases/download/v1.4.0/age-v1.4.0-linux-amd64.tar.gz
echo "63d2f666efd5456eff86c956449ecb322f2b6eb6c5a5af4714ebb318650867cd  age-v1.4.0-linux-amd64.tar.gz" | sha256sum -c
tar xzf age-v1.4.0-linux-amd64.tar.gz
sudo install -m 755 age/age /usr/local/bin/age
age --version    # v1.4.0

# Configuração com as chaves: só o deploy lê
sudo mkdir -p /etc/contai
sudo install -m 600 -o deploy -g deploy /opt/contai/infra/backup/backup.env.example /etc/contai/backup.env
sudo nano /etc/contai/backup.env

# Agendamento
sudo cp /opt/contai/infra/backup/contai-backup.{service,timer} /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now contai-backup.timer
```

### Testar
```bash
sudo systemctl start contai-backup.service       # roda agora, sem esperar as 3h
journalctl -u contai-backup.service -n 20        # tem que terminar com "Backup enviado"
systemctl list-timers contai-backup.timer        # próxima execução
```
Confira os três arquivos em `diario/` no R2 e o check verde no Healthchecks.

O deploy atualiza o `backup.sh` sozinho. Se o `.service` ou o `.timer` mudar, repita o bloco "Agendamento".

## Restaurar

### Teste no PC (a cada 3 meses, ADR 0013)
Baixe o `banco-....dump.age` pelo painel do R2 e, no PowerShell, com o banco local rodando:

```powershell
age -d -i $HOME\Documents\contai-backup-chave.txt -o banco.dump banco-AAAA-MM-DD_HHMMSS.dump.age
docker cp banco.dump contai-dev-postgres-1:/tmp/banco.dump
docker exec contai-dev-postgres-1 createdb -U postgres contai_restore
docker exec contai-dev-postgres-1 pg_restore -U postgres -d contai_restore /tmp/banco.dump
docker exec contai-dev-postgres-1 psql -U postgres -d contai_restore -c "SELECT count(*) FROM lancamento"
```

Ele vai para um banco separado e não mexe no de desenvolvimento. No fim, apague os dados reais do PC:

```powershell
docker exec contai-dev-postgres-1 dropdb -U postgres contai_restore
docker exec -u root contai-dev-postgres-1 rm /tmp/banco.dump
Remove-Item banco.dump
```

### VPS nova (a antiga foi perdida)
1. Prepare a VPS (`docs/deploy.md`). Em vez de criar um `.env`, abra o `env-....age` no PC e use-o em `/opt/contai/.env`.
   Confira o `TAILSCALE_IP`, que muda na VPS nova.
2. Suba só o Postgres. Ele cria o banco vazio e a role do app:
   `docker compose -f infra/docker-compose.prod.yml --env-file .env up -d postgres` (com `IMAGE_TAG` definida).
3. Copie o `banco.dump` já aberto para a VPS e restaure **antes** de subir a API:
   ```bash
   docker cp banco.dump contai-prod-postgres-1:/tmp/banco.dump
   docker exec contai-prod-postgres-1 sh -c 'pg_restore -U "$POSTGRES_USER" -d "$DB_NAME" --clean --if-exists --exit-on-error /tmp/banco.dump'
   ```
4. Os dados do NPM estão em `npm-....tar.gz.age`; extraia no volume `npm_data` ou refaça o painel (`infra/npm/README.md`).
5. Rode o deploy, confira os dados no app e apague os arquivos abertos do PC e da VPS.
