# Architecture Decision Records

Decisões de arquitetura do ContAI. Cada arquivo registra **uma** decisão: contexto, decisão e consequências.

## Regras

- Um ADR por decisão, curto (meia página).
- ADR aceito não é reescrito. Mudou de ideia? Crie um novo ADR e marque o antigo como `Substituída por NNNN`.
- Só decisões caras de mudar: framework, banco, autenticação, modelo de dados central, infra, fluxo de trabalho.
- Novo ADR: copie `template.md`, use o próximo número e abra um PR `docs/adr-NNNN-titulo`.

## Índice

| # | Decisão | Status |
|---|---------|--------|
| [0001](0001-registrar-decisoes-com-adr.md) | Registrar decisões com ADRs | Aceita |
| [0002](0002-monolito-modular-em-monorepo.md) | Monólito modular em monorepo | Aceita |
| [0003](0003-quarkus-na-jvm.md) | Backend em Quarkus na JVM | Substituída por 0017 |
| [0004](0004-react-spa-estatica.md) | Frontend React + TypeScript servido como estático | Aceita |
| [0005](0005-postgres-pgvector-role-por-app.md) | PostgreSQL + pgvector, com database e role por aplicação | Aceita |
| [0006](0006-vps-com-docker-compose.md) | Hospedagem em VPS com Docker Compose | Aceita |
| [0007](0007-borda-cloudflare-npm-tailscale.md) | Cloudflare + Nginx Proxy Manager na borda, Tailscale na administração | Substituída por 0016 |
| [0008](0008-login-google-jwt-em-cookie.md) | Login com Google e JWT em cookie HttpOnly | Substituída por 0018 |
| [0009](0009-acesso-por-solicitacao-aprovada.md) | Acesso por solicitação aprovada pelo ADMIN | Substituída por 0018 |
| [0010](0010-isolamento-por-user-id.md) | Isolamento entre usuários por `user_id` | Aceita |
| [0011](0011-dinheiro-bigdecimal-e-saldo-calculado.md) | Dinheiro em `BigDecimal` e saldo calculado | Aceita |
| [0012](0012-ci-cd-github-actions-ghcr.md) | CI/CD com GitHub Actions, GHCR e deploy via Tailscale | Aceita |
| [0013](0013-backup-pg-dump-criptografado.md) | Backup com `pg_dump` criptografado fora da VPS | Aceita |
| [0014](0014-fluxo-git-develop-main.md) | Fluxo Git com `develop` padrão e `main` em produção | Aceita |
| [0015](0015-clean-architecture-pacotes-por-camada.md) | Clean Architecture com pacotes por camada | Aceita |
| [0016](0016-cloudflare-tunnel-na-borda.md) | Cloudflare Tunnel na borda, sem portas públicas na VPS | Aceita |
| [0017](0017-spring-boot-na-jvm.md) | Backend em Spring Boot na JVM | Aceita |
| [0018](0018-autenticacao-senha-e-aprovacao.md) | Login com e-mail e senha, JWT + refresh token e aprovação no usuário | Aceita |
| [0019](0019-nomes-em-portugues.md) | Nomes em português no banco e no domínio | Aceita |
| [0020](0020-frontend-organizado-por-funcionalidade.md) | Frontend organizado por funcionalidade | Aceita |
| [0021](0021-promocao-a-admin-e-admin-inicial-descartavel.md) | Promoção a ADMIN e ADMIN inicial descartável | Aceita |
| [0022](0022-saldo-inicial-e-transferencia-em-duas-linhas.md) | Saldo inicial pelo saldo de hoje e transferência em duas linhas | Aceita |
| [0023](0023-backup-alerta-externo-e-trava.md) | Alerta de backup fora da VPS e trava contra exclusão | Aceita |
| [0024](0024-categorias-por-usuario.md) | Categorias por usuário, opcionais e com tipo fixo | Aceita |
| [0025](0025-dias-uteis-e-feriados-nacionais.md) | Dias úteis por tipo de movimento e feriados nacionais calculados no código | Aceita |
| [0026](0026-recorrencias-previsto-calculado.md) | Recorrências com previsto calculado e ocorrência gravada só quando algo acontece | Aceita |
| [0027](0027-cartoes-fatura-calculada.md) | Cartões com fatura calculada e pagamento como lançamento próprio | Aceita |
| [0028](0028-painel-calculado-na-hora.md) | Painel calculado na hora, num módulo que só lê os outros | Aceita |
| [0029](0029-senha-de-8-caracteres-e-lista-de-comuns.md) | Senha de 8 caracteres e bloqueio das mais comuns | Aceita |
| [0030](0030-investimento-como-conta-com-valor-informado.md) | Investimento como conta, com valor informado e rendimento calculado | Aceita |
| [0031](0031-posso-comprar-regra-fixa.md) | "Posso comprar?" com regra fixa e gasto do dia a dia descontado | Aceita |
