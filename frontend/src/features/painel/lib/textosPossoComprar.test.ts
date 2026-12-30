import type { RespostaDaCompra } from '@/features/painel/api/possoComprar';
import {
  avisosDaCompra,
  destaqueDaConta,
  formaDePagar,
  pesoNaRenda,
  precoDaOpcao,
  respostaPrincipal,
  rotuloDaCompra,
  rotuloDaSobra,
  rotuloDoQueFalta,
  saldoDaOpcao,
  seloDaOpcao,
} from '@/features/painel/lib/textosPossoComprar';
import {
  aVista,
  comPoucoUso,
  contaFalsa,
  etapaFalsa,
  opcaoFalsa,
  respostaFalsa,
} from '@/features/painel/test/possoComprarFalso';

const HOJE = '2027-01-05';
const limpo = (texto: string) => texto.replace(/\u00a0/g, ' ');

function principal(resposta: RespostaDaCompra, valor = '2000.00') {
  const { titulo, texto, tom } = respostaPrincipal(resposta, valor, HOJE);
  return { titulo: limpo(titulo), texto: limpo(texto), tom };
}

describe('resposta principal', () => {
  it('sem renda', () => {
    expect(
      principal(respostaFalsa({ situacao: 'SEM_RENDA', recomendada: null, opcoes: [] })),
    ).toEqual({
      titulo: 'Ainda não consigo avaliar',
      texto: 'Falta saber quanto você recebe. Cadastre seu salário em Recorrências e volte aqui.',
      tom: 'marca',
    });
  });

  it('conta negativa, com o ano quando não é o atual', () => {
    const em = (contaNegativaEm: string) =>
      principal(respostaFalsa({ situacao: 'CONTA_NEGATIVA', recomendada: null, contaNegativaEm }));
    expect(em('2027-02-06')).toEqual({
      titulo: 'Agora não',
      texto: 'Mesmo sem essa compra, sua conta deve ficar negativa em 6 de fevereiro.',
      tom: 'erro',
    });
    expect(em('2028-01-06').texto).toContain('em 6 de janeiro de 2028.');
  });

  describe('esperar', () => {
    const NEGATIVA = 'À vista, a conta ficaria negativa.';
    const SEM_DATA = 'Também não encontrei uma data nos próximos 6 meses em que ela caiba à vista.';
    const esperar = (dados: Partial<RespostaDaCompra>) =>
      principal(respostaFalsa({ situacao: 'ESPERAR', recomendada: null, ...dados }));

    it('sem cartão, só o motivo à vista', () => {
      expect(esperar({ opcoes: [aVista()] })).toEqual({
        titulo: 'Melhor esperar',
        texto: `${NEGATIVA} ${SEM_DATA}`,
        tom: 'erro',
      });
    });

    it('com cartão, o limite vem antes do peso na renda', () => {
      const renda = opcaoFalsa({ impedimento: 'RENDA' });
      expect(esperar({ opcoes: [aVista(), renda] }).texto).toBe(
        `${NEGATIVA} Parcelada, ela pesa demais na sua renda ou no seu saldo. ${SEM_DATA}`,
      );
      const limite = opcaoFalsa({ parcelas: 4, impedimento: 'LIMITE' });
      expect(esperar({ opcoes: [aVista(), renda, limite] }).texto).toBe(
        `${NEGATIVA} No cartão, a compra passa do limite disponível. ${SEM_DATA}`,
      );
    });

    it('com a data em que cabe', () => {
      expect(esperar({ opcoes: [aVista()], cabeAVistaEm: '2027-03-08' }).texto).toBe(
        `${NEGATIVA} Pelo que está cadastrado, dá para pagar à vista a partir de 8 de março.`,
      );
    });

    it('com menos de 30 dias de uso, não promete data', () => {
      const pouco = comPoucoUso({ situacao: 'ESPERAR', recomendada: null, opcoes: [aVista()] });
      expect(principal(pouco).texto).toBe(
        `${NEGATIVA} Ainda não sei dizer quando vai caber, porque conheço pouco dos seus gastos.`,
      );
    });
  });

  describe('só mostra', () => {
    const FIM = 'Se for pouco para você, espere. Com 30 dias de uso, eu passo a recomendar.';

    it('no cartão, com data próxima', () => {
      expect(principal(comPoucoUso())).toEqual({
        titulo: 'Em 3x, sobram R$ 73 por dia',
        texto: `É o que resta para mercado, transporte, lazer e o resto, até 6 de fevereiro. À vista não cabe. ${FIM}`,
        tom: 'marca',
      });
    });

    it('à vista, com data distante', () => {
      const resposta = comPoucoUso({
        recomendada: 0,
        opcoes: [aVista({ impedimento: null, sobraPorDia: '71.00', sobraAte: '2027-05-06' })],
      });
      expect(principal(resposta)).toEqual({
        titulo: 'À vista, sobram R$ 71 por dia',
        texto: `É o que resta para mercado, transporte, lazer e o resto, em média, nos próximos meses. ${FIM}`,
        tom: 'marca',
      });
    });

    it.each([
      ['2027-03-06', 'até 6 de março'],
      ['2027-03-07', 'em média, nos próximos meses'],
    ])('60 dias é o limite para mostrar a data: %s', (sobraAte, trecho) => {
      const resposta = comPoucoUso({ opcoes: [aVista(), opcaoFalsa({ sobraAte })] });
      expect(principal(resposta).texto).toContain(trecho);
    });
  });

  describe('recomenda à vista', () => {
    const MENOR = 'No dia com menor saldo, 6 de janeiro, ainda sobram R$ 500,10 na conta.';
    const resposta = (dados: Partial<RespostaDaCompra> = {}, total = '2000.00') =>
      respostaFalsa({
        recomendada: 0,
        opcoes: [aVista({ impedimento: null, menorSaldo: '500.10', total })],
        ...dados,
      });

    it('sem desconto nem rendimento', () => {
      expect(principal(resposta())).toEqual({
        titulo: 'Pode comprar à vista',
        texto: MENOR,
        tom: 'marca',
      });
    });

    it('com desconto e rendimento', () => {
      const completa = resposta(
        { rendimentoParcelando: { parcelas: 12, valor: '16.90' } },
        '1900.00',
      );
      expect(principal(completa).texto).toBe(
        `Você economiza R$ 100,00 com o desconto. ${MENOR} Parcelar em 12x renderia cerca de R$ 16 a mais, só se o dinheiro ficar aplicado.`,
      );
    });
  });

  describe('recomenda no cartão', () => {
    const NEGATIVA = 'À vista, a conta ficaria negativa.';
    const MAIS = 'Mais parcelas também cabem, mas não precisa.';

    it('com o motivo de não ser uma parcela a menos', () => {
      expect(principal(respostaFalsa())).toEqual({
        titulo: 'Melhor em 3x de R$ 666,68',
        texto: `${NEGATIVA} Em 2x, as parcelas pesariam mais de 30% da sua renda.`,
        tom: 'marca',
      });
    });

    it('em 2x, fala da fatura do 1x', () => {
      const umaVez = opcaoFalsa({ parcelas: 1, impedimento: 'RENDA' });
      const duas = opcaoFalsa({ parcelas: 2, valorDaPrimeiraParcela: '1000.00' });
      expect(
        principal(respostaFalsa({ recomendada: 2, opcoes: [aVista(), umaVez, duas] })).texto,
      ).toBe(`${NEGATIVA} Em 1x, a fatura pesaria mais de 30% da sua renda.`);
    });

    it('em 1x, com à vista apertada e mais parcelas que cabem', () => {
      const apertada = aVista({ impedimento: null, apertada: true, menorSaldo: '80.00' });
      const opcoes = [apertada, opcaoFalsa({ parcelas: 1 }), opcaoFalsa({ parcelas: 2 })];
      expect(principal(respostaFalsa({ recomendada: 1, opcoes }))).toEqual({
        titulo: 'Melhor em 1x no cartão',
        texto: `À vista até cabe, mas sobrariam só R$ 80,00 em 6 de janeiro. ${MAIS}`,
        tom: 'marca',
      });
    });

    it('não diz que mais parcelas cabem se todas têm impedimento, nem culpa a renda por outro', () => {
      const opcoes = [
        aVista(),
        opcaoFalsa({ parcelas: 1, impedimento: 'SALDO' }),
        opcaoFalsa({ parcelas: 2 }),
        opcaoFalsa({ parcelas: 3, impedimento: 'SALDO' }),
      ];
      expect(principal(respostaFalsa({ recomendada: 2, opcoes })).texto).toBe(NEGATIVA);
    });
  });
});

describe('avisos', () => {
  const textos = (resposta: RespostaDaCompra) =>
    avisosDaCompra(resposta).map(({ texto }) => limpo(texto));

  it('um texto para cada, na ordem da API, e link só na receita atrasada', () => {
    const resposta = respostaFalsa({
      avisos: ['POUCO_USO', 'GASTO_BAIXO', 'APERTADO', 'RECEITA_ATRASADA'],
    });
    resposta.considerado = {
      ...resposta.considerado,
      diasDeUso: 45,
      gastoDoDiaADiaMensal: '120.00',
    };
    expect(textos(resposta)).toEqual([
      'Baseado em só 45 dias de gastos. Use como referência, não como certeza.',
      'Você registrou só R$ 120,00 por mês de gastos do dia a dia. Se gasta mais do que isso, esta resposta está otimista.',
      'Cabe, mas fica apertado: no dia com menor saldo, sobra menos do que você costuma gastar em uma semana.',
      'Você tem uma receita atrasada, que não entrou na conta. Se ela já caiu, confirme em Recorrências.',
    ]);
    expect(avisosDaCompra(resposta).filter(({ comLink }) => comLink)).toHaveLength(1);
  });

  it.each([
    [10, 'são só 10 dias de uso'],
    [1, 'é só 1 dia de uso'],
    [0, 'você começou a usar hoje'],
  ])('só mostra, com %i dias', (diasDeUso, trecho) => {
    const resposta = comPoucoUso();
    resposta.considerado = { ...resposta.considerado, diasDeUso };
    expect(textos(resposta)).toEqual([
      `Ainda conheço pouco dos seus gastos: ${trecho}. Por isso mostro a conta, sem recomendar.`,
    ]);
  });

  it('sem renda, nenhum', () => {
    expect(textos(respostaFalsa({ situacao: 'SEM_RENDA', avisos: ['RECEITA_ATRASADA'] }))).toEqual(
      [],
    );
  });
});

describe('linha da forma de pagar', () => {
  const recomenda = { situacao: 'RECOMENDA', recomendada: 3 } as const;

  it.each([
    ['Melhor opção', 'marca', opcaoFalsa({ apertada: true }), recomenda],
    ['Falta saldo', 'erro', opcaoFalsa({ impedimento: 'SALDO' }), recomenda],
    ['Pesa na renda', 'erro', opcaoFalsa({ impedimento: 'RENDA' }), recomenda],
    ['Passa do limite', 'erro', opcaoFalsa({ impedimento: 'LIMITE' }), recomenda],
    ['Apertado', 'alerta', opcaoFalsa({ parcelas: 4, apertada: true }), recomenda],
    ['Cabe', 'sucesso', opcaoFalsa({ parcelas: 4 }), recomenda],
    ['Cabe', 'sucesso', opcaoFalsa(), { situacao: 'SO_MOSTRA', recomendada: 3 } as const],
  ])('selo %s (%s)', (texto, tom, opcao, resposta) => {
    expect(seloDaOpcao(opcao, resposta)).toEqual({ texto, tom });
  });

  it('preço', () => {
    const preco = (...args: Parameters<typeof precoDaOpcao>) => limpo(precoDaOpcao(...args));
    expect(preco(opcaoFalsa())).toBe('R$ 666,68 por mês');
    expect(preco(opcaoFalsa({ parcelas: 1 }))).toBe('R$ 666,68');
    expect(preco(aVista({ total: '1900.00' }))).toBe('R$ 1.900,00');
  });

  it('peso na renda', () => {
    const TEXTO = 'Somando todas as parcelas, 24% da renda';
    expect(pesoNaRenda(opcaoFalsa(), false)).toBe(TEXTO);
    expect(pesoNaRenda(opcaoFalsa({ parcelas: 1 }), false)).toBe(TEXTO);
    // Impedida por passar de 30%: "30%" pareceria erro
    expect(pesoNaRenda(opcaoFalsa({ percentualDaRenda: 30.1 }), false)).toContain('31% da renda');
    expect(pesoNaRenda(aVista(), false)).toBeNull();
    expect(pesoNaRenda(opcaoFalsa(), true)).toBeNull();
  });

  it('menor saldo com a data, ou quanto sobra quando não recomenda', () => {
    const saldo = saldoDaOpcao(opcaoFalsa(), 'RECOMENDA', HOJE);
    expect(limpo(saldo.texto)).toBe('Menor saldo: R$ 1.750,68');
    expect(saldo.data).toBe('em 6 de janeiro');
    expect(limpo(saldoDaOpcao(opcaoFalsa(), 'SO_MOSTRA', HOJE).texto)).toBe('Sobram R$ 73 por dia');
    expect(saldoDaOpcao(aVista(), 'SO_MOSTRA', HOJE)).toEqual({
      texto: 'Conta negativa',
      data: null,
    });
  });

  it('a forma de pagar no meio da frase', () => {
    expect(formaDePagar(aVista())).toBe('à vista');
    expect(formaDePagar(opcaoFalsa({ parcelas: 1 }))).toBe('em 1x no cartão');
    expect(limpo(formaDePagar(opcaoFalsa()))).toBe('em 3x de R$ 666,68');
  });
});

describe('conta', () => {
  it.each([
    ['à vista', 0, [null, null], ['Esta compra', null]],
    ['1x', 1, [0, 1], ['Esta compra (a 1ª parcela sai em 11 de fevereiro)', 'Esta compra']],
    [
      'uma parcela por etapa',
      3,
      [1, 2],
      ['Esta compra (1ª de 3 parcelas)', 'Esta compra (2ª de 3 parcelas)'],
    ],
    [
      'várias numa etapa',
      12,
      [1, 4],
      ['Esta compra (1ª de 12 parcelas)', 'Esta compra (2ª a 4ª de 12 parcelas)'],
    ],
    ['todas na primeira etapa', 2, [2, 2], ['Esta compra', null]],
    ['nenhuma nova depois', 3, [1, 1], ['Esta compra (1ª de 3 parcelas)', null]],
  ])('rótulo da compra: %s', (_, parcelas, pagas, rotulos) => {
    const etapas = pagas.map((parcelasPagas) => etapaFalsa({ parcelasPagas }));
    const conta = contaFalsa({ etapas });
    expect(etapas.map((_, indice) => rotuloDaCompra({ parcelas, conta }, indice, HOJE))).toEqual(
      rotulos,
    );
  });

  it('rótulo da sobra', () => {
    expect(rotuloDaSobra(etapaFalsa(), HOJE)).toBe('Sobra até 6 de janeiro, véspera de receber');
    expect(rotuloDaSobra(etapaFalsa({ vesperaDeReceber: false }), HOJE)).toBe(
      'Sobra até 6 de janeiro',
    );
    expect(rotuloDaSobra(etapaFalsa({ sobra: '-0.01' }), HOJE)).toBe('Falta em 6 de janeiro');
  });

  it('rótulo do que falta pagar', () => {
    expect(rotuloDoQueFalta(contaFalsa())).toBe('Depois disso, ainda falta pagar 2 parcelas');
    expect(rotuloDoQueFalta(contaFalsa({ parcelasAPagar: 1 }))).toBe(
      'Depois disso, ainda falta pagar 1 parcela',
    );
  });

  describe('destaque', () => {
    const destaque = (...args: Parameters<typeof destaqueDaConta>) => {
      const { titulo, texto } = destaqueDaConta(...args);
      return [limpo(titulo), texto];
    };
    const semGasto = contaFalsa({ etapas: [etapaFalsa({ gastoDoDiaADia: null })] });

    it('falta saldo, mesmo sem conhecer os gastos', () => {
      const falta = { menorSaldo: '-150.00' };
      const esperado = ['Faltam R$ 150,00', 'A conta ficaria negativa em 6 de janeiro.'];
      expect(destaque(aVista(falta), HOJE)).toEqual(esperado);
      expect(destaque(aVista({ ...falta, conta: semGasto }), HOJE)).toEqual(esperado);
    });

    it.each([
      ['2027-02-10', 'Dá R$ 69 por dia, por 36 dias', '10 de fevereiro'],
      ['2027-01-06', 'Dá R$ 69 por dia, por 1 dia', '6 de janeiro'],
    ])('sem conhecer os gastos, até %s', (sobraAte, titulo, data) => {
      const opcao = opcaoFalsa({ sobraPorDia: '69.44', sobraAte, conta: semGasto });
      expect(destaque(opcao, HOJE)).toEqual([
        titulo,
        `Para mercado, transporte, lazer e o resto, até ${data}.`,
      ]);
    });

    it('com os gastos descontados, também com outro impedimento', () => {
      const esperado = [
        'Sobram R$ 1.750,68',
        'Em 6 de janeiro, já com seus gastos do dia a dia descontados.',
      ];
      expect(destaque(opcaoFalsa(), HOJE)).toEqual(esperado);
      expect(destaque(opcaoFalsa({ impedimento: 'RENDA' }), HOJE)).toEqual(esperado);
    });
  });
});
