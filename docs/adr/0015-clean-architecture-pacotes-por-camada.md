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

**Dentro do módulo**, cada camada se divide por tipo de classe, com a mesma estrutura em todos os módulos
(inclusive `shared`) e nomes de pacote em inglês (termo técnico). Um subpacote só é criado quando tem classe.

| Camada | Subpacote | O que fica nele |
|---|---|---|
| `domain` | `model` | entidades, enums e regras de domínio (`Usuario`, `Situacao`, `RegrasSenha`) |
| | `repository` | interfaces de repositório (`UsuarioRepository`) |
| | `exception` | exceções de regra; hoje só em `domain.shared` (`RegraDeNegocioException`) |
| `application` | `usecase` | um caso de uso por classe, com sufixo `UseCase` e método `executar` (`EntrarUseCase`); peças de apoio usadas só pelos casos de uso ficam aqui, sem `public` |
| | `port` | interfaces para o que a infra implementa e não é repositório (`CodificadorSenha`, `CurrentUser`) |
| | `dto` | o que os casos de uso devolvem, com sufixo `Dto` (`UsuarioDto`); a entidade do domínio não sai da `application` |
| | `exception` | exceções do fluxo da aplicação (`CredenciaisInvalidasException`) |
| `infra` | `persistence` | entidades JPA, repositórios do Spring Data e as implementações dos repositórios do `domain` |
| | `security` | implementações ligadas a autenticação: hash de senha, JWT, usuário atual |
| | `config` | beans e propriedades de configuração (`@Configuration`, `@ConfigurationProperties`), como o `Clock` |
| `api` | `controller` | controllers REST |
| | `dto` | entrada e saída do HTTP, com sufixos `Request` e `Response` (`LoginRequest`, `UsuarioResponse`) |
| | `handler` | tratamento global de erros; hoje só em `api.shared` (`GlobalExceptionHandler`) |

Os sufixos `Request` e `Response` da `api` evitam confundir os DTOs do HTTP com os `Dto` da `application`;
o controller converte entre eles.

## Alternativas consideradas
- Módulo primeiro (`conta.domain`, `conta.api`): mantém junto o que muda junto, mas repete as camadas em cada módulo.
- Camadas sem subpacote de módulo: mistura todos os domínios e enfraquece o ADR 0002.
- Entidade JPA como domínio: menos código, mas acopla as regras ao JPA.

## Consequências
- (+) Regras testáveis sem banco, e camadas visíveis na raiz do projeto.
- (+) Toda classe nova tem um lugar óbvio, igual em todos os módulos e camadas.
- (−) As peças de apoio sem `public` obrigam os testes dos casos de uso a ficarem no mesmo pacote (`usecase`).
- (−) Exige mapear entre entidade de domínio e entidade JPA.
- (−) Uma mudança em um módulo passa por várias pastas.
- (−) A direção das dependências depende de revisão enquanto não houver checagem automática.
