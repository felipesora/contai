import {
  avisoDasParcelas,
  avisoDoCredito,
  rotuloDaSituacao,
  temParcelaPaga,
  textoDasParcelas,
} from './textosFatura';

describe('textoDasParcelas', () => {
  it('a sobra dos centavos vai na primeira', () => {
    expect(textoDasParcelas('300.00', 3)).toMatch(/^3 parcelas de R\$\s100,00$/);
    expect(textoDasParcelas('100.00', 3)).toMatch(/^1 de R\$\s33,34 e 2 de R\$\s33,33$/);
    expect(textoDasParcelas('0.05', 3)).toMatch(/^1 de R\$\s0,03 e 2 de R\$\s0,01$/);
  });
});

describe('avisoDasParcelas', () => {
  it('diz quantas e de quais faturas; à vista não avisa', () => {
    expect(avisoDasParcelas({ primeiraFatura: '2026-12', parcelas: 3 })).toBe(
      'As 3 parcelas saem, das faturas de dezembro de 2026 a fevereiro de 2027.',
    );
    expect(avisoDasParcelas({ primeiraFatura: '2026-12', parcelas: 1 })).toBeNull();
  });
});

describe('temParcelaPaga', () => {
  it('olha só as faturas em que a compra tem parcela', () => {
    const faturas = [
      { mesReferencia: '2026-11' as const, situacao: 'PAGA' as const, quitadaNaFatura: null },
      { mesReferencia: '2026-12' as const, situacao: 'ABERTA' as const, quitadaNaFatura: null },
    ];
    expect(temParcelaPaga({ primeiraFatura: '2026-11', parcelas: 2 }, faturas)).toBe(true);
    expect(temParcelaPaga({ primeiraFatura: '2026-12', parcelas: 2 }, faturas)).toBe(false);
  });

  it('a quitada junto com uma paga trava do mesmo jeito', () => {
    const quitada = {
      mesReferencia: '2026-12' as const,
      situacao: 'SEM_COBRANCA' as const,
      quitadaNaFatura: '2027-01' as const,
    };
    expect(temParcelaPaga({ primeiraFatura: '2026-11', parcelas: 2 }, [quitada])).toBe(true);
    expect(temParcelaPaga({ primeiraFatura: '2027-01', parcelas: 1 }, [quitada])).toBe(false);
  });
});

describe('avisoDoCredito', () => {
  const ABATE = 'Esse valor abate a próxima fatura.';
  const COBRIU = 'O crédito da fatura anterior cobriu esta.';

  it.each([
    ['ABERTA', '-10.00', '0.00', null],
    ['SEM_COBRANCA', '0.00', '0.00', null],
    ['ABERTA', '50.00', '0.00', ABATE],
    ['SEM_COBRANCA', '50.00', '0.00', ABATE],
    ['FECHADA', '-20.00', '80.00', null],
    ['SEM_COBRANCA', '0.00', '100.00', COBRIU],
    ['SEM_COBRANCA', '16.66', '1083.32', `${COBRIU} ${ABATE}`],
    // Sem compras a cobrir, o crédito só passa por ela
    ['SEM_COBRANCA', '80.00', '80.00', ABATE],
  ] as const)('%s com total %s e crédito %s', (situacao, total, creditoAnterior, texto) => {
    const fatura = { situacao, total, creditoAnterior, quitadaNaFatura: null };
    expect(avisoDoCredito(fatura)).toBe(texto);
  });

  it('com o crédito já usado, não diz que vai abater', () => {
    const quitadaNaFatura = '2027-02' as const;
    const fatura = { situacao: 'SEM_COBRANCA' as const, total: '50.00', quitadaNaFatura };
    expect(avisoDoCredito({ ...fatura, creditoAnterior: '0.00' })).toBeNull();
  });
});

describe('rotuloDaSituacao', () => {
  it.each([
    ['FUTURA', 'Futura'],
    ['ABERTA', 'Aberta'],
    ['FECHADA', 'Fechada, esperando pagamento'],
    ['ATRASADA', 'Atrasada'],
    ['SEM_COBRANCA', 'Nada a pagar'],
  ] as const)('%s é "%s"', (situacao, rotulo) => {
    expect(rotuloDaSituacao({ situacao, pagamento: null })).toBe(rotulo);
  });

  it('paga diz o dia do pagamento', () => {
    const conta = { id: 'c-1', nome: 'Inter', arquivada: false };
    const pagamento = { lancamentoId: 'l-1', data: '2027-01-11', conta };
    expect(rotuloDaSituacao({ situacao: 'PAGA', pagamento })).toBe('Paga em 11/01/2027');
  });
});
