# 0021 — Promoção a ADMIN e ADMIN inicial descartável

**Status:** Proposta · 2026-12-15 · Complementa a [0018](0018-autenticacao-senha-e-aprovacao.md)

## Contexto
Pela 0018, o único ADMIN possível é o criado na inicialização com `ADMIN_EMAIL` e `ADMIN_INITIAL_PASSWORD`,
e cadastro pela tela nunca cria ADMIN. Usar o e-mail pessoal em `ADMIN_EMAIL` mistura a conta de administração
com a conta de uso diário e deixa o e-mail pessoal no `.env` do servidor. Usar um e-mail fictício resolve
isso, mas aí a pessoa precisa de duas contas e trocar de sessão para administrar. Faltava um jeito de a conta
pessoal virar ADMIN.

## Decisão
**Promoção.** Um ADMIN promove um usuário a ADMIN em `POST /api/admin/usuarios/{id}/promover`.
- Só um ADMIN `APROVADO` promove. Usuário comum recebe 403 do Spring Security; o caso de uso ainda
  confere o papel no banco e responde 404, como as outras ações do ADMIN.
- Só um usuário `APROVADO` que ainda não é ADMIN pode ser promovido; fora disso, 422. Usuário inexistente, 404.
- A promoção não incrementa o `versao_token` nem revoga refresh tokens: o papel vem do banco a cada
  requisição (0018), então vale na sessão já aberta.
- Não existe rebaixar ADMIN a usuário comum. Para tirar o acesso de um ADMIN, outro ADMIN o bloqueia.
  O frontend avisa disso na confirmação.

**ADMIN inicial descartável.** O ADMIN da inicialização funciona como o `root` da VPS: é usado só para
começar e depois fica bloqueado.
- `ADMIN_EMAIL` é um e-mail fictício em formato válido, nunca o pessoal.
- Roteiro: entrar com o ADMIN inicial, trocar a senha, cadastrar a conta pessoal, aprovar, promover;
  depois, com a conta pessoal, bloquear o ADMIN inicial.
- O ADMIN bloqueado continua com papel ADMIN. Como a inicialização só cria um ADMIN se não existe
  nenhum, ela não cria outro.
- A senha do ADMIN inicial fica no gerenciador de senhas. Se o único ADMIN ativo esquecer a senha,
  o ADMIN inicial é desbloqueado direto no banco (passo a passo em `docs/deploy.md`).

## Alternativas consideradas
- `ADMIN_EMAIL` com o e-mail pessoal: uma conta só, mas o e-mail pessoal fica no `.env` e a conta
  do dia a dia nasce com a senha definida no servidor.
- Promover por SQL no banco de produção: sem código novo, mas é acesso manual ao banco para uma ação
  do dia a dia, sem as regras do domínio e sem teste.
- Inicialização recriar o ADMIN quando todos os ADMINs estão bloqueados: recuperaria o acesso sozinha,
  mas quem tem acesso ao `.env` ganharia um ADMIN a cada reinício. A recuperação pelo banco é manual
  e deliberada.
- Rebaixar ADMIN: ninguém precisa hoje; bloquear já tira o acesso. Fica para quando houver o caso.

## Consequências
- (+) A conta pessoal administra sem trocar de sessão, e o `.env` não tem e-mail pessoal.
- (+) O ADMIN inicial bloqueado não pode ser usado, mesmo com a senha vazada.
- (−) Todo ADMIN tem os mesmos poderes, inclusive bloquear outros ADMINs e gerar senha temporária
  para eles. Aceito: os ADMINs são as pessoas do projeto.
- (−) Promover não tem volta pela tela; só bloqueando a conta.
- (−) Recuperar o acesso, se o único ADMIN ativo esquecer a senha, exige entrar no banco de produção.
