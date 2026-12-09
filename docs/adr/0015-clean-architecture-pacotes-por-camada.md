# 0015 — Clean Architecture com pacotes por camada

**Status:** Proposta · 2026-12-01

## Contexto
O ADR 0002 define um monólito modular, mas não detalha as camadas internas. As regras financeiras
(saldo, fatura, recorrência) precisam ser testáveis sem banco e sem HTTP, e os dois desenvolvedores
precisam seguir a mesma organização.

## Decisão
Clean Architecture com pacotes `br.com.contai.<camada>.<modulo>`. Complementa o ADR 0002, cujos módulos
continuam os mesmos:
- `domain`: entidades, regras e interfaces de repositório; Java puro.
- `application`: casos de uso; depende só de `domain`. Aceita anotações do Spring (`@Service`, `@Transactional`).
- `infra`: implementações com Spring Data JPA e outros detalhes técnicos; depende de `application` e `domain`.
- `api`: controllers e DTOs; depende de `application` e `domain`, nunca de `infra`.

Interfaces só onde há algo a isolar, como repositórios e usuário atual; casos de uso são classes.

## Alternativas consideradas
- Módulo primeiro (`conta.domain`, `conta.api`): mantém junto o que muda junto, mas repete as camadas em cada módulo.
- Camadas sem subpacote de módulo: mistura todos os domínios e enfraquece o ADR 0002.
- Entidade JPA como domínio: menos código, mas acopla as regras ao JPA.

## Consequências
- (+) Regras testáveis sem banco, e camadas visíveis na raiz do projeto.
- (−) Exige mapear entre entidade de domínio e entidade JPA.
- (−) Uma mudança em um módulo passa por várias pastas.
- (−) A direção das dependências depende de revisão enquanto não houver checagem automática.
