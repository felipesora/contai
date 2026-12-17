# 0024 — Categorias por usuário, opcionais e com tipo fixo

**Status:** Proposta · 2026-12-17 · Isolamento pela [0010](0010-isolamento-por-user-id.md), aprovação pela [0018](0018-autenticacao-senha-e-aprovacao.md)

## Contexto
Receitas e despesas ainda não têm categoria, e sem ela não dá para saber para onde o dinheiro vai.
A regra de criar categorias na aprovação estava só na 0009, que foi substituída pela 0018 sem levar essa
parte. Já existem lançamentos em produção, gravados sem categoria.

## Decisão
**Categoria.**
- Cada pessoa tem as próprias categorias. Categoria de outro usuário responde 404 (0010).
- Categoria tem nome e tipo, `RECEITA` ou `DESPESA`. O tipo não muda depois de criado.
- O nome não se repete no mesmo tipo, sem diferenciar maiúsculas e contando as arquivadas. O mesmo nome
  pode existir uma vez em cada tipo.
- A categoria é opcional. "Sem categoria" é `categoria_id` nulo, não uma linha da tabela.
- Transferência e saldo inicial nunca têm categoria.
- No banco, `lancamento` aponta para `categoria` por `(categoria_id, user_id, tipo)`. Assim o próprio banco
  recusa categoria de outra pessoa, de tipo diferente do lançamento, ou em transferência e saldo inicial.

**Lista inicial.** Cada pessoa recebe esta lista quando é aprovada, e depois pode mudar todas:

| Tipo | Categorias |
|---|---|
| `DESPESA` (10) | Moradia, Mercado, Restaurantes e delivery, Transporte, Saúde, Educação, Lazer, Assinaturas, Compras pessoais, Impostos e taxas |
| `RECEITA` (4) | Salário, Renda extra, Rendimentos, Presentes |

- Quem já foi aprovado é quem tem `aprovado_em` preenchido, não quem está `APROVADO` agora: um bloqueado
  que já foi aprovado volta direto para `APROVADO` ao ser desbloqueado (0018), sem passar pela aprovação.

**Cartão.** A categoria fica em cada compra do cartão. O pagamento da fatura não tem categoria: se tivesse,
todos os gastos do cartão virariam um só.

## Alternativas consideradas
- Categorias iguais para todos: ninguém poderia renomear ou criar as suas sem mudar a de todo mundo.
- Categoria obrigatória: obrigaria uma categoria fictícia para lançamentos antigos e para quem não quer
  classificar, e uma coluna `NOT NULL` quebraria o rollback para a versão que grava sem ela.
- Subcategorias: mais telas e mais regras de total para pouco ganho na v1; dá para adicionar depois.

## Consequências
- (+) O banco garante o isolamento e o tipo certo da categoria, mesmo com bug na aplicação.
- (+) Lançamentos antigos continuam válidos, sem categoria.
- (−) A lista inicial existe em mais de um lugar (migration, seed de dev e código da aprovação) e pode divergir.
