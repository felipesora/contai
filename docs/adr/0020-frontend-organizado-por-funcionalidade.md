# 0020 — Frontend organizado por funcionalidade

**Status:** Proposta · 2026-12-14

## Contexto
O frontend começou organizado por tipo de arquivo (`api/`, `hooks/`, `lib/`, `pages/`, `components/`).
Com a autenticação (#64), o código de uma única funcionalidade ficou espalhado em cinco pastas, e as
próximas (contas, lançamentos, cartões) repetiriam o padrão. Para mexer em uma funcionalidade era
preciso abrir pastas distantes, e não ficava claro o que é compartilhado e o que é de uma tela só.

## Decisão
Cada funcionalidade fica em `src/features/<modulo>/`, com as subpastas que precisar (`api`, `hooks`,
`lib`, `components`, `pages`). Os módulos seguem os nomes do backend (`auth`, `conta`, `lancamento`...).
As pastas da raiz de `src/` guardam só o que é compartilhado:
- `api/`: cliente HTTP, rotas da API, validação de respostas
- `components/`: `ui/` (genéricos), `form/` (formulário) e `layout/` (estrutura do app)
- `lib/`, `hooks/`, `test/`: utilitários, hooks e helpers de teste usados por mais de um módulo

Regra de dependência: uma feature pode importar das pastas compartilhadas, mas o compartilhado não
importa de features, e uma feature não importa de outra (exceto `auth`, que todas usam para a sessão).

## Alternativas consideradas
- Manter a organização por tipo: simples no começo, mas espalha cada funcionalidade e não escala.
- Feature-based completo, sem pastas compartilhadas: duplicaria componentes como `Campo` e `Alerta`.

## Consequências
- (+) Tudo de uma funcionalidade fica junto, inclusive os testes.
- (+) Segue a mesma divisão por módulo do backend (ADR 0015).
- (−) É preciso decidir, para cada arquivo novo, se ele é de uma feature ou compartilhado.
- (−) As páginas antigas (`pages/Dashboard`, `pages/NaoEncontrada`) ficam na raiz até virarem feature.
