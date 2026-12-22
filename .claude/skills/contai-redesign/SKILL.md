---
name: contai-redesign
description: Implementa uma issue do redesign do frontend seguindo o mockup em docs/design
argument-hint: "[número da issue] [escopo opcional]"
disable-model-invocation: true
---

Issue e escopo: $ARGUMENTS

Se não houver número, pergunte qual é a issue e pare.

Leia `.claude/skills/contai-issues/SKILL.md` e siga as seções de 1 a 6 dela, com
as mesmas paradas para a minha aprovação. As regras abaixo são o que muda numa
issue do redesign.

## Antes do plano
- Leia `docs/design/contai-redesign.html` inteiro. Ele é a referência de cores,
  espaçamentos, layout, textos do menu e comportamento, nos temas claro e escuro.
- Confira na issue o "Depende de". Se alguma dependência não estiver na
  `develop`, me avise e pare.
- Rode `git fetch` e saia da `develop` atualizada: outra pessoa pode estar
  fazendo outra issue do redesign ao mesmo tempo.

## Como usar o mockup
- É referência visual, não código para copiar. O formato não é React, os dados
  são fictícios e as contas feitas nele não são regra de negócio.
- Use os tokens do `src/index.css`. Não escreva cor fixa em componente.
- Reaproveite os componentes de `components/`. Se faltar um, diga no plano antes
  de criar.
- Se o mockup e o app divergirem numa informação ou ação, vale o app: não remova
  nada que já existe. Me mostre a divergência no plano.
- Se a tela não está no mockup, siga o estilo das que estão e descreva no plano
  como ela vai ficar.

## Limites
- Só a issue pedida. O que achar fora dela, anote no PR e não mexa.
- Não mude regra de negócio, cálculo, chamada de API nem contrato. Mude texto só
  se a issue pedir.
- Mantenha os estados de carregando, vazio e erro.
- Mantenha a acessibilidade: foco visível, navegação por teclado, rótulos para
  leitor de tela, contraste de 4,5:1 nos dois temas e alvos de toque de 44px.
- Dependência nova só com a minha aprovação.

## Verificar
Além dos testes, do lint e do build, confira cada tela alterada:
- em 1366px e em 375px;
- no tema claro e no escuro;
- com o menu aberto e recolhido, se a issue mexe no layout.

Se não conseguir abrir o navegador, diga isso e liste o que eu preciso conferir.
