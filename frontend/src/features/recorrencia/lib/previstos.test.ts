import type { Previstos } from '@/features/recorrencia/api/previstos';
import { previstoFalso } from '@/features/recorrencia/test/backendRecorrencias';
import {
  acoesDaSituacao,
  chaveDoPrevisto,
  dataSugeridaParaConfirmar,
  estaNaLista,
  limitesDoAjuste,
  referenteA,
  rotuloSituacao,
  textoDaData,
} from './previstos';

describe('previstos', () => {
  it('a chave junta recorrência e mês de referência', () => {
    expect(chaveDoPrevisto({ recorrenciaId: 'r-1', mesReferencia: '2027-01' })).toBe('r-1-2027-01');
  });

  it('procura a chave nos atrasados e no mês', () => {
    const previstos: Previstos = {
      atrasados: [previstoFalso({ recorrenciaId: 'r-1', mesReferencia: '2026-11' })],
      doMes: [previstoFalso({ recorrenciaId: 'r-2', mesReferencia: '2027-01' })],
    };
    expect(estaNaLista(previstos, 'r-1-2026-11')).toBe(true);
    expect(estaNaLista(previstos, 'r-2-2027-01')).toBe(true);
    expect(estaNaLista(previstos, 'r-2-2027-02')).toBe(false);
    expect(estaNaLista(undefined, 'r-1-2026-11')).toBe(false);
  });

  it('rótulo da situação; o confirmado diz recebido ou pago', () => {
    expect(rotuloSituacao({ situacao: 'PREVISTO', tipo: 'DESPESA', cartao: null })).toBe(
      'Previsto',
    );
    expect(rotuloSituacao({ situacao: 'A_CONFIRMAR', tipo: 'DESPESA', cartao: null })).toBe('Hoje');
    expect(rotuloSituacao({ situacao: 'ATRASADO', tipo: 'DESPESA', cartao: null })).toBe(
      'Atrasado',
    );
    expect(rotuloSituacao({ situacao: 'CONFIRMADO', tipo: 'RECEITA', cartao: null })).toBe(
      'Recebido',
    );
    expect(rotuloSituacao({ situacao: 'CONFIRMADO', tipo: 'DESPESA', cartao: null })).toBe('Pago');
    expect(rotuloSituacao({ situacao: 'PULADO', tipo: 'RECEITA', cartao: null })).toBe('Pulado');
  });

  it('no cartão, o atrasado aguarda confirmação: quem se paga é a fatura', () => {
    const cartao = { id: 'k-1', nome: 'Inter', arquivado: false };
    expect(rotuloSituacao({ situacao: 'ATRASADO', tipo: 'DESPESA', cartao })).toBe(
      'Aguardando confirmação',
    );
  });

  it('ações de cada situação', () => {
    expect(acoesDaSituacao('PREVISTO')).toBe('pendente');
    expect(acoesDaSituacao('A_CONFIRMAR')).toBe('pendente');
    expect(acoesDaSituacao('ATRASADO')).toBe('pendente');
    expect(acoesDaSituacao('CONFIRMADO')).toBe('nenhuma');
    expect(acoesDaSituacao('PULADO')).toBe('pulado');
  });

  it('"referente a" só quando a data cai em outro mês, com o ano se for outro', () => {
    expect(referenteA({ data: '2027-01-10', mesReferencia: '2027-01' })).toBeNull();
    expect(referenteA({ data: '2027-02-01', mesReferencia: '2027-01' })).toBe(
      'referente a janeiro',
    );
    expect(referenteA({ data: '2026-12-31', mesReferencia: '2027-01' })).toBe(
      'referente a janeiro de 2027',
    );
  });

  it('confirmar sugere hoje só quando a data ainda não chegou, pela situação', () => {
    const hoje = '2026-12-19';
    expect(dataSugeridaParaConfirmar({ situacao: 'PREVISTO', data: '2027-01-05' }, hoje)).toBe(
      hoje,
    );
    expect(dataSugeridaParaConfirmar({ situacao: 'ATRASADO', data: '2026-12-05' }, hoje)).toBe(
      '2026-12-05',
    );
    expect(dataSugeridaParaConfirmar({ situacao: 'A_CONFIRMAR', data: hoje }, hoje)).toBe(hoje);
  });

  it('o ajuste vai do dia 1 do mês anterior ao último dia do seguinte', () => {
    expect(limitesDoAjuste('2027-01')).toEqual({ min: '2026-12-01', max: '2027-02-28' });
    expect(limitesDoAjuste('2028-01')).toEqual({ min: '2027-12-01', max: '2028-02-29' });
  });

  describe('textoDaData', () => {
    it('pendente mostra só a data', () => {
      expect(textoDaData(previstoFalso({ dataPrevista: '2027-01-11' }))).toBe('11/01/2027');
    });

    it('pendente movido pela regra diz por quê', () => {
      expect(
        textoDaData(previstoFalso({ dataPrevista: '2027-01-11', dataDaRegra: '2027-01-10' })),
      ).toBe('11/01/2027 (10/01/2027 é domingo)');
    });

    it('confirmado em outro dia mostra o previsto e o pagamento', () => {
      const conta = previstoFalso({
        situacao: 'CONFIRMADO',
        data: '2026-12-21',
        dataPrevista: '2026-12-10',
      });
      expect(textoDaData(conta)).toBe('Previsto 10/12/2026 · Pago em 21/12/2026');
      expect(textoDaData({ ...conta, tipo: 'RECEITA' })).toBe(
        'Previsto 10/12/2026 · Recebido em 21/12/2026',
      );
      expect(textoDaData({ ...conta, cartao: { id: 'k', nome: 'Nubank', arquivado: false } })).toBe(
        'Previsto 10/12/2026 · Comprado em 21/12/2026',
      );
    });

    it('confirmado no dia previsto mostra uma data só', () => {
      expect(
        textoDaData(
          previstoFalso({ situacao: 'CONFIRMADO', data: '2026-12-10', dataPrevista: '2026-12-10' }),
        ),
      ).toBe('10/12/2026');
    });

    it('confirmado de um dia movido explica o previsto', () => {
      expect(
        textoDaData(
          previstoFalso({
            situacao: 'CONFIRMADO',
            data: '2027-01-13',
            dataPrevista: '2027-01-11',
            dataDaRegra: '2027-01-10',
          }),
        ),
      ).toBe('Previsto 11/01/2027 (10/01/2027 é domingo) · Pago em 13/01/2027');
    });
  });
});
