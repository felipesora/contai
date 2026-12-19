import { formatarMoeda } from '@/lib/formatadores';
import type { Previstos } from '@/features/recorrencia/api/previstos';
import { previstoFalso } from '@/features/recorrencia/test/backendRecorrencias';
import {
  acoesDaSituacao,
  chaveDoPrevisto,
  dataSugeridaParaConfirmar,
  efeitoNoSaldo,
  estaNaLista,
  limitesDoAjuste,
  perguntaAnterior,
  referenteA,
  rotuloSituacao,
  rotuloDaData,
  textoConfirmar,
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
    expect(rotuloSituacao({ situacao: 'PREVISTO', tipo: 'DESPESA' })).toBe('Previsto');
    expect(rotuloSituacao({ situacao: 'A_CONFIRMAR', tipo: 'DESPESA' })).toBe('Hoje');
    expect(rotuloSituacao({ situacao: 'ATRASADO', tipo: 'DESPESA' })).toBe('Atrasado');
    expect(rotuloSituacao({ situacao: 'CONFIRMADO', tipo: 'RECEITA' })).toBe('Recebido');
    expect(rotuloSituacao({ situacao: 'CONFIRMADO', tipo: 'DESPESA' })).toBe('Pago');
    expect(rotuloSituacao({ situacao: 'PULADO', tipo: 'RECEITA' })).toBe('Pulado');
  });

  it('ações de cada situação', () => {
    expect(acoesDaSituacao('PREVISTO')).toBe('pendente');
    expect(acoesDaSituacao('A_CONFIRMAR')).toBe('pendente');
    expect(acoesDaSituacao('ATRASADO')).toBe('pendente');
    expect(acoesDaSituacao('CONFIRMADO')).toBe('nenhuma');
    expect(acoesDaSituacao('PULADO')).toBe('pulado');
  });

  it('o botão é "Recebi" na receita e "Paguei" na despesa', () => {
    expect(textoConfirmar('RECEITA')).toBe('Recebi');
    expect(textoConfirmar('DESPESA')).toBe('Paguei');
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

  it('a pergunta de data anterior traz o saldo e a data informados, com o texto do tipo', () => {
    const conta = { saldoInformado: '1000.00', dataReferencia: '2026-12-19' };
    const saldo = `${formatarMoeda('1000.00')} que você informou em 19/12/2026`;
    expect(perguntaAnterior('RECEITA', conta)).toBe(
      `Esse dinheiro já estava no saldo de ${saldo}?`,
    );
    expect(perguntaAnterior('DESPESA', conta)).toBe(
      `Esse pagamento já tinha saído do saldo de ${saldo}?`,
    );
  });

  it('com "Não", o rótulo da data pergunta quando o dinheiro mudou', () => {
    expect(rotuloDaData('RECEITA', '')).toBe('Data');
    expect(rotuloDaData('RECEITA', 'sim')).toBe('Data');
    expect(rotuloDaData('RECEITA', 'nao')).toBe('Em que dia caiu?');
    expect(rotuloDaData('DESPESA', 'nao')).toBe('Em que dia você pagou?');
  });

  it('o efeito no saldo usa o valor digitado', () => {
    expect(efeitoNoSaldo('sim', '5.000,00')).toBe(
      'O saldo da conta não muda. O lançamento entra só no histórico.',
    );
    expect(efeitoNoSaldo('nao', '5.000,00')).toBe(
      `O saldo da conta muda em ${formatarMoeda('5000.00')}.`,
    );
    expect(efeitoNoSaldo('nao', 'abc')).toBe('O saldo da conta muda.');
  });
});
