import {
  aplicacaoFalsa,
  itemFalso,
  produtoFalso,
} from '@/features/investimento/test/backendInvestimentos';
import { previaDoResgate, previaDoValor } from './previas';

/** Vale 1.500: informado 1.000 em 10/12, mais 500 aplicados em 15/12. */
const produto = {
  ...produtoFalso({
    valorAtual: '1500.00',
    aplicado: '1400.00',
    resgatado: '200.00',
    atualizadoEm: '2026-12-10',
  }),
  historico: [
    aplicacaoFalsa({ data: '2026-12-15' }),
    itemFalso({ data: '2026-12-10', valor: '1000.00' }),
  ],
};

describe('previaDoValor', () => {
  it.each([
    { caso: 'depois de tudo', data: '2026-12-20', valor: '1568.25', variacao: '68.25' },
    {
      caso: 'no dia da aplicação, ela já conta',
      data: '2026-12-15',
      valor: '1500.00',
      variacao: '0.00',
    },
    {
      caso: 'antes da aplicação, ela não conta',
      data: '2026-12-12',
      valor: '1050.00',
      variacao: '50.00',
    },
    { caso: 'no dia do último valor', data: '2026-12-10', valor: '990.00', variacao: '-10.00' },
  ])('$caso: $variacao', ({ data, valor, variacao }) => {
    expect(previaDoValor(produto, valor, data)).toEqual({ soHistorico: false, variacao });
  });

  it('desconta o resgate e a despesa antiga que vieram depois', () => {
    const comSaidas = {
      ...produto,
      historico: [
        aplicacaoFalsa({ tipo: 'RESGATE', data: '2026-12-15', valor: '100.00' }),
        itemFalso({ tipo: 'DESPESA', data: '2026-12-14', valor: '10.00', variacao: null }),
      ],
    };
    expect(previaDoValor(comSaidas, '1610.00', '2026-12-12')).toEqual({
      soHistorico: false,
      variacao: '0.00',
    });
  });

  it('antes do último valor, entra só no histórico', () => {
    expect(previaDoValor(produto, '1.00', '2026-12-09')).toEqual({ soHistorico: true });
  });
});

describe('previaDoResgate', () => {
  const hoje = '2026-12-20';

  it('parcial diminui o valor atual', () => {
    expect(previaDoResgate(produto, { valor: '300.00', data: hoje, total: false })).toEqual({
      tipo: 'parcial',
      passaAValer: '1200.00',
    });
  });

  it('parcial no dia do último valor conta como depois dele', () => {
    const resgate = { valor: '300.00', data: '2026-12-10', total: false };
    expect(previaDoResgate(produto, resgate)).toMatchObject({ tipo: 'parcial' });
  });

  it('parcial antes do último valor não muda o valor atual', () => {
    const resgate = { valor: '300.00', data: '2026-12-09', total: false };
    expect(previaDoResgate(produto, resgate)).toEqual({ tipo: 'valorNaoMuda' });
  });

  it('parcial maior que o valor atual não tem prévia: a API recusa', () => {
    expect(previaDoResgate(produto, { valor: '1500.01', data: hoje, total: false })).toBeNull();
  });

  it('total aceita mais que o valor atual, e o rendimento soma o que já foi resgatado', () => {
    expect(previaDoResgate(produto, { valor: '1600.00', data: hoje, total: true })).toEqual({
      tipo: 'total',
      rendimentoFinal: '400.00',
    });
  });

  it('total antes de outra movimentação não tem prévia: a API recusa', () => {
    const resgate = { valor: '1600.00', data: '2026-12-14', total: true };
    expect(previaDoResgate(produto, resgate)).toBeNull();
  });
});
