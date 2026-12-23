# 0029 — Senha de 8 caracteres e bloqueio das mais comuns

**Status:** Proposta · 2026-12-22 · Altera o tamanho mínimo da senha definido na [0018](0018-autenticacao-senha-e-aprovacao.md)

## Contexto
A 0018 exige senha de no mínimo 10 caracteres. É muito para parte do público do app, que inclui pessoas leigas.
Só baixar o mínimo abriria espaço para senhas como `12345678`, num app público, com dados financeiros e sem
segundo fator.

## Decisão
Vale onde a senha é criada: cadastro, troca de senha e ADMIN inicial. O login não muda, e ninguém precisa
trocar a senha que já tem.
- De 8 caracteres a 72 bytes em UTF-8 (limite do BCrypt).
- São recusadas as senhas de uma lista das mais comuns (`SenhasComuns`), sem diferenciar maiúsculas de
  minúsculas, e as de um caractere só repetido.
- A comparação é com a senha inteira: `minha12345678` é aceita.
- Não se exige maiúscula, número nem símbolo, e espaços são aceitos, para permitir frases.
- A lista fica só no backend. O frontend confere o tamanho e mostra a recusa que vem da API.

## Alternativas consideradas
- Manter 10 caracteres: mais seguro, mas atrapalha quem o app quer atender.
- Exigir número e símbolo: aceita `Senha@123` e recusa `gatoazulfeliz`. O NIST (SP 800-63B) recomenda bloquear
  senhas comuns em vez de exigir tipos de caractere.
- Consultar um serviço de senhas vazadas: cobre muito mais, mas o cadastro passa a depender de um serviço externo.
- Copiar a lista para o frontend: avisaria antes do envio, mas as duas cópias sairiam de sincronia.

## Consequências
- (+) Senha mais curta e fácil de criar, sem aceitar as primeiras que um atacante testa.
- (−) 8 caracteres é menos que os 15 que o NIST pede na revisão 4 quando a senha é o único fator. Aceito pelo
  público do app; um segundo fator seria o próximo reforço.
- (−) A lista só pega o que está nela: uma variação como `flamengo2` passa.
- (−) O travamento após 5 erros é por e-mail e não impede testar uma mesma senha em muitas contas. Contra isso
  só ajudam a lista e o rate limit da Cloudflare.
- (−) Se o banco vazar, senhas mais curtas são mais fáceis de quebrar; o BCrypt só atrasa.
- (−) Num banco sem ADMIN, a API não sobe se a `ADMIN_INITIAL_PASSWORD` for uma senha comum.
