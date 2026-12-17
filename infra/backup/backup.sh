#!/usr/bin/env bash
# Backup diário da produção (ADR 0013 e 0023). Quem roda é o contai-backup.timer, como usuário deploy.
# Copia o banco e a configuração, criptografa com age e envia para o Cloudflare R2. Nada fica na VPS,
# e os dados nunca são gravados em disco sem criptografia.
# Configuração em /etc/contai/backup.env (modelo: backup.env.example). Passo a passo: docs/backup.md.
set -Eeuo pipefail
umask 077

PASTA="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CHAVE_PUBLICA="$PASTA/chave-publica.txt"
ENV_PRODUCAO="${ENV_PRODUCAO:-/opt/contai/.env}"
POSTGRES="${POSTGRES_CONTAINER:-contai-prod-postgres-1}"
NPM="${NPM_CONTAINER:-contai-prod-npm-1}"

: "${R2_ENDPOINT:?}" "${R2_BUCKET:?}" "${R2_ACCESS_KEY_ID:?}" "${R2_SECRET_ACCESS_KEY:?}" "${HEALTHCHECK_URL:?}"

# O rclone lê o destino "r2:" destas variáveis, sem arquivo de configuração
export RCLONE_CONFIG_R2_TYPE=s3
export RCLONE_CONFIG_R2_PROVIDER=Cloudflare
export RCLONE_CONFIG_R2_ENDPOINT="$R2_ENDPOINT"
export RCLONE_CONFIG_R2_ACCESS_KEY_ID="$R2_ACCESS_KEY_ID"
export RCLONE_CONFIG_R2_SECRET_ACCESS_KEY="$R2_SECRET_ACCESS_KEY"
# A chave só enxerga este bucket e não pode criar outros
export RCLONE_CONFIG_R2_NO_CHECK_BUCKET=true
# Depois de enviar, o rclone 1.60 (Ubuntu 24.04) relê o arquivo pela versão, o que o R2 não aceita (erro 501).
# Quem confere o envio é o "rclone check" abaixo.
export RCLONE_CONFIG_R2_NO_HEAD=true

TMP="$(mktemp -d)"

avisar() { # $1: "" = deu certo, "/start" = começou, "/fail" = falhou
  curl -fsS -m 10 --retry 3 -o /dev/null "${HEALTHCHECK_URL}$1"
}

ao_sair() {
  local codigo=$?
  rm -rf "$TMP"
  if [ "$codigo" -ne 0 ]; then
    echo "Backup FALHOU (código $codigo)" >&2
    avisar /fail || true
  fi
}
trap ao_sair EXIT

avisar /start || true

AGORA="$(TZ=America/Sao_Paulo date +%F_%H%M%S)"
BANCO="$TMP/banco-$AGORA.dump.age"
NPM_DADOS="$TMP/npm-$AGORA.tar.gz.age"
ENV_COPIA="$TMP/env-$AGORA.age"

# As variáveis entre aspas simples são do container do Postgres, não da VPS
# shellcheck disable=SC2016
docker exec "$POSTGRES" sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$DB_NAME"' |
  age -R "$CHAVE_PUBLICA" -o "$BANCO"

# O painel do Nginx Proxy Manager é configurado à mão e não está no repositório
docker exec "$NPM" tar -C /data --exclude=./logs -czf - . |
  age -R "$CHAVE_PUBLICA" -o "$NPM_DADOS"

age -R "$CHAVE_PUBLICA" -o "$ENV_COPIA" "$ENV_PRODUCAO"

# Só a criptografia já ocupa uns 1.700 bytes: um arquivo perto disso está vazio por dentro
conferir_tamanho() { # $1: arquivo, $2: mínimo em bytes
  local tamanho
  tamanho="$(stat -c %s "$1")"
  if [ "$tamanho" -lt "$2" ]; then
    echo "Arquivo pequeno demais: $(basename "$1") tem $tamanho bytes" >&2
    exit 1
  fi
}
conferir_tamanho "$BANCO" 10000
conferir_tamanho "$NPM_DADOS" 5000
conferir_tamanho "$ENV_COPIA" 1800

# Toda cópia vai para diario/; a de domingo também para semanal/ e a do dia 1º para mensal/.
# Quem apaga as antigas é o próprio R2, pelas regras de cada pasta (docs/backup.md).
PASTAS=(diario)
if [ "$(TZ=America/Sao_Paulo date +%u)" = 7 ]; then PASTAS+=(semanal); fi
if [ "$(TZ=America/Sao_Paulo date +%d)" = 01 ]; then PASTAS+=(mensal); fi

for pasta in "${PASTAS[@]}"; do
  rclone --config /dev/null copy "$TMP" "r2:$R2_BUCKET/$pasta"
  rclone --config /dev/null check --one-way "$TMP" "r2:$R2_BUCKET/$pasta"
done

avisar "" || echo "Backup enviado, mas o aviso ao Healthchecks falhou" >&2
echo "Backup enviado: $AGORA (${PASTAS[*]})"
