# 0003 — Backend em Quarkus na JVM

**Status:** Substituída por [0017](0017-spring-boot-na-jvm.md) · 2026-12-01

## Contexto
O backend roda numa VPS que também hospedará outros sistemas, então memória e tempo de startup
importam. A equipe trabalha com Java.

## Decisão
Java 21 com Quarkus, Maven, Hibernate ORM Panache, Flyway (migrations aplicadas no startup) e
Hibernate Validator. Roda na JVM; native image fica fora do início.

## Alternativas consideradas
- Spring Boot: mais conhecido, mas consome mais memória e sobe mais devagar.
- Native image: menor consumo, mas build lento e mais atrito com bibliotecas; pode ser avaliado depois.

## Consequências
- (+) Baixo consumo e Dev Services/Testcontainers para testes com Postgres real.
- (−) Ecossistema menor que o do Spring; algumas respostas exigem ler a documentação do Quarkus.
