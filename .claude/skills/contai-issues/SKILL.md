---
name: contai-issues
description: Implementa uma issue do GitHub com plano aprovado, testes e checklist
argument-hint: "[número da issue] [escopo opcional]"
disable-model-invocation: true
---

Issue e escopo: $ARGUMENTS

O primeiro valor é o número da issue. O que vier depois é o escopo desta
sessão; se não vier nada, faça a issue toda. Se não houver número, pergunte
qual é e pare.

## 1. Entender
- Leia a issue inteira com `gh issue view <número> --comments`.
- Leia os ADRs citados nela e o código que será afetado.
- Rode `git status`. Se houver mudanças não commitadas, me avise.

## 2. Planejar e parar
Não altere nenhum arquivo nem crie a branch ainda. Me mostre:
- arquivos que vai mudar;
- como cada item do checklist será atendido e qual teste vai cobrir;
- dúvidas ou conflitos com o código atual ou com os ADRs;
- uma sugestão de nome de branch e de qual branch ela sai.

Termine perguntando se aprovo o plano e o nome da branch. Espere minha resposta.

## 3. Implementar
- Crie a branch aprovada e siga o plano.
- Se precisar sair do plano, pare e me pergunte.

## 4. Verificar
- Rode os testes, o lint e o build do que mudou.
- Se algo falhar, corrija ou me mostre o erro. Não diga que passou sem ter rodado.

## 5. Explicar e parar
Não faça commit, push nem PR ainda. Me explique para eu entender de verdade,
não só uma lista de arquivos:
- **O que mudou:** o comportamento antes e depois, em linguagem simples.
- **Como funciona:** o fluxo passo a passo, citando arquivo e função.
- **Decisões:** por que fez assim, que alternativa descartou e o que saiu
  diferente do plano.
- **Riscos:** o que pode quebrar, o que não foi testado e o que ficou de fora.
- **Revise no diff:** os 2 ou 3 trechos mais críticos, com arquivo e linha.
- **Como testar:** os passos para eu conferir manualmente.
- **Checklist:** cada item feito ou não, arquivo e teste que cobre.

Termine perguntando se aprovo o commit e a abertura do PR. Dúvida ou pedido de
ajuste não é aprovação: responda ou ajuste, refaça a seção 4 se mudou código e
pergunte de novo.

## 6. Commit e PR (só depois da minha aprovação)
- Confira com `git status` e `git diff` que só entra o que é desta issue.
- Faça o commit no padrão de mensagens do repositório e o push da branch.
- Abra o PR com `gh pr create`, com resumo, decisões, como testar e riscos.
- Use `Closes #<número>` só se a issue estiver completa. Se foi parcial, use
  `Refs #<número>`.
- Marque na issue só os itens feitos e verificados.
- Me mande o link do PR. Não faça merge.