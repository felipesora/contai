# 0023 — Alerta de backup fora da VPS e trava contra exclusão

**Status:** Proposta · 2026-12-16 · Complementa a [0013](0013-backup-pg-dump-criptografado.md)

## Contexto
A 0013 prevê o alerta pelo Uptime Kuma, que rodaria na mesma VPS do backup: se ela cair, o alerta cai junto.
E a chave que envia os backups também consegue apagá-los, então quem invadir a VPS apagaria as cópias.

## Decisão
- O alerta é o **Healthchecks.io**: o script avisa quando começa, termina ou falha. Se o aviso não chega, ele
  manda e-mail. Substitui o Uptime Kuma só para o backup.
- O bucket tem **trava de 7 dias** (R2 bucket lock): nenhuma cópia recente pode ser apagada ou sobrescrita.
- As cópias antigas são apagadas pelas regras do próprio R2, por pasta (`diario/`, `semanal/`, `mensal/`).
- O backup inclui o `.env` de produção, criptografado como o resto.
- A chave do `age` é pós-quântica (`age1pq1...`), padrão das versões novas.

## Alternativas consideradas
- Uptime Kuma na VPS: não avisa quando a VPS inteira cai.
- Script apagar as cópias antigas: um erro nele, ou um invasor, apagaria backup bom.

## Consequências
- (+) Backup parado gera aviso mesmo com a VPS fora do ar.
- (−) Mais um serviço externo. Ele só recebe o horário e o resultado, nunca dados.
- (−) O `age` do Ubuntu 24.04 é antigo demais para essa chave; é instalado do GitHub, com hash conferido.
- (−) Quem tiver a chave secreta abre também os segredos do `.env`.
