import { vencimentoFalso } from '@/features/painel/test/backendPainel';
import {
  chaveDoVencimento,
  dataSugerida,
  linkDaFatura,
  ondeCai,
  previstoDoVencimento,
  textoDoBotao,
  ultimoDiaDoMes,
} from './vencimentos';

const fatura = vencimentoFalso({
  tipo: 'FATURA',
  nome: 'Fatura Inter',
  cartao: { id: 'k-1', nome: 'Inter' },
  recorrenciaId: null,
  acao: 'PAGAR',
});

describe('vencimentos', () => {
  it('o texto do botão vem da ação, do movimento e do cartão', () => {
    expect(textoDoBotao(vencimentoFalso())).toBe('Paguei');
    expect(textoDoBotao(vencimentoFalso({ movimento: 'RECEITA' }))).toBe('Recebi');
    expect(
      textoDoBotao(vencimentoFalso({ conta: null, cartao: { id: 'k-1', nome: 'Inter' } })),
    ).toBe('Confirmar na fatura');
    expect(textoDoBotao(fatura)).toBe('Pagar fatura');
    expect(textoDoBotao({ ...fatura, acao: null })).toBeNull();
  });

  it('mostra a conta ou o cartão', () => {
    expect(ondeCai(vencimentoFalso())).toBe('Nubank');
    expect(ondeCai(vencimentoFalso({ conta: null, cartao: { id: 'k-1', nome: 'Inter' } }))).toBe(
      'Inter',
    );
    expect(ondeCai(fatura)).toBe('Inter');
  });

  it('só a fatura tem link, para o mês dela', () => {
    expect(linkDaFatura(fatura)).toBe('/cartoes/k-1?fatura=2027-01');
    expect(linkDaFatura(vencimentoFalso())).toBeNull();
  });

  it('a chave separa recorrência e fatura do mesmo mês', () => {
    expect(chaveDoVencimento(vencimentoFalso())).not.toBe(chaveDoVencimento(fatura));
  });

  it('converte para o formato dos diálogos', () => {
    const previsto = previstoDoVencimento({
      ...vencimentoFalso({ conta: null, cartao: { id: 'k-1', nome: 'Inter' } }),
      recorrenciaId: 'r-1',
    });
    expect(previsto).toMatchObject({
      recorrenciaId: 'r-1',
      tipo: 'DESPESA',
      cartao: { id: 'k-1', nome: 'Inter', arquivado: false },
    });
  });

  it('data futura vira hoje; a de hoje ou passada fica', () => {
    const hoje = '2027-01-15';
    expect(dataSugerida({ data: '2027-01-20' }, hoje)).toBe(hoje);
    expect(dataSugerida({ data: '2027-01-15' }, hoje)).toBe(hoje);
    expect(dataSugerida({ data: '2026-12-10' }, hoje)).toBe('2026-12-10');
  });

  it('último dia do mês, com fevereiro bissexto', () => {
    expect(ultimoDiaDoMes('2027-01')).toBe('2027-01-31');
    expect(ultimoDiaDoMes('2028-02')).toBe('2028-02-29');
  });
});
