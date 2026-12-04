# 0017 — Backend em Spring Boot na JVM

**Status:** Proposta · 2026-12-04 · Substitui a [0003](0003-quarkus-na-jvm.md)

## Contexto
A 0003 escolheu Quarkus por memória e tempo de startup. Na prática, esse ganho pesa pouco aqui:
a VPS tem 8 GB de RAM, a API sobe uma vez por deploy e a native image (a maior vantagem do Quarkus)
ficou de fora. Já a equipe domina Spring Boot e está aprendendo, ao mesmo tempo, VPS, Docker,
Cloudflare, Tailscale e CI/CD. O backend ainda é só esqueleto, então trocar agora custa pouco;
depois da etapa 4 ficaria caro.

## Decisão
Java 21 com Spring Boot (versão estável mais recente), Maven, Spring Web, Spring Data JPA, Flyway
(migrations no startup), Bean Validation e Actuator para health. Roda na JVM.
A organização em camadas da 0015 continua igual; só os adaptadores mudam de framework.

## Alternativas consideradas
- Manter Quarkus: menor consumo e startup mais rápido, mas a diferença (~100–200 MB) não importa
  numa VPS de 8 GB e cada etapa andaria mais devagar com um framework menos familiar.
- Quarkus em native image: menor consumo ainda, mas build lento e mais atrito com bibliotecas.

## Consequências
- (+) Produtividade: a equipe resolve problemas sem depender da documentação a cada passo.
- (+) Stack mais comum no mercado Java brasileiro, o que ajuda o projeto como portfólio.
- (−) Mais memória e startup mais lento que o Quarkus; aceito pela folga da VPS.
- (−) Migração do esqueleto: `pom.xml`, `application.properties` (perfis viram `application-{perfil}.properties`),
  exception mapper vira `@RestControllerAdvice`, testes com Testcontainers no lugar de Dev Services.
- (−) O health muda de `/q/health` para `/actuator/health`: ajustar frontend, proxy do Vite, NPM e a issue #33.
  Em produção, expor só `health` do Actuator.
- (−) `CLAUDE.md` e o job de backend do CI precisam ser atualizados junto com a migração.
