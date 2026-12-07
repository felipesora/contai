# 0013 — Backup com `pg_dump` criptografado fora da VPS

**Status:** Aceita · 2026-12-01

## Contexto
Os dados são financeiros e reais, e a VPS é um ponto único de falha. Snapshot do provedor não é
suficiente, porque fica no mesmo lugar que o servidor.

## Decisão
- `pg_dump -Fc` diário às 3h, junto com o volume de dados do Nginx Proxy Manager.
- Criptografado com `age` antes de sair da VPS; a chave privada fica fora dela (gerenciador de senhas).
- Enviado com `rclone` para o Cloudflare R2 (ou Backblaze B2), com chave restrita ao bucket.
- Retenção: 7 diários, 4 semanais e 6 mensais.
- Monitor push no Uptime Kuma alerta se o backup não reportar sucesso em 24h.
- Restore testado num Postgres local a cada 3 meses.
- Nenhum dado real entra em produção antes do backup estar funcionando.

## Consequências
- (+) Perda máxima aceita: 24 horas de lançamentos.
- (+) Custo próximo de zero (cerca de 100 MB, dentro da cota gratuita).
- (−) Backup sem restore testado não conta; o teste periódico é obrigatório.
