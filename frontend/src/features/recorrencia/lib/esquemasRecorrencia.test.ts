import { esquemaRecorrencia, paraDadosDaApi, type FormRecorrencia } from './esquemasRecorrencia';

const valido: FormRecorrencia = {
  tipo: 'DESPESA',
  nome: 'Aluguel',
  valor: '1.500,00',
  saiDe: 'CONTA',
  contaId: 'c-1',
  cartaoId: '',
  categoriaId: '',
  frequencia: 'MENSAL',
  mesDoAno: '1',
  tipoRegra: 'DIA_FIXO',
  numeroRegra: '10',
  inicio: '2027-01',
};

const erros = (dados: Partial<FormRecorrencia>) => {
  const resultado = esquemaRecorrencia.safeParse({ ...valido, ...dados });
  return resultado.success
    ? {}
    : Object.fromEntries(resultado.error.issues.map((i) => [i.path.join('.'), i.message]));
};

describe('esquemaRecorrencia', () => {
  it('aceita um formulário completo', () => {
    expect(erros({})).toEqual({});
  });

  it('dia fixo vai de 1 a 31, dia útil de 1 a 15', () => {
    expect(erros({ numeroRegra: '' })).toEqual({ numeroRegra: 'Informe um dia de 1 a 31.' });
    expect(erros({ numeroRegra: '32' })).toEqual({ numeroRegra: 'Informe um dia de 1 a 31.' });
    expect(erros({ tipoRegra: 'DIA_UTIL', numeroRegra: '16' })).toEqual({
      numeroRegra: 'Informe um dia útil de 1 a 15.',
    });
    expect(erros({ tipoRegra: 'DIA_UTIL', numeroRegra: '15' })).toEqual({});
  });

  it('o último dia do mês não pede número', () => {
    expect(erros({ tipoRegra: 'ULTIMO_DIA', numeroRegra: '' })).toEqual({});
  });

  it('pede a conta, o nome e um valor maior que zero', () => {
    expect(erros({ contaId: '' })).toEqual({ contaId: 'Escolha a conta.' });
    expect(erros({ nome: '  ' })).toEqual({ nome: 'Informe o nome.' });
    expect(erros({ valor: '0' })).toEqual({ valor: 'O valor precisa ser maior que zero.' });
  });
});

describe('paraDadosDaApi', () => {
  it('despesa vai negativa, sem categoria vira null e a mensal não tem mês do ano', () => {
    expect(paraDadosDaApi(valido)).toEqual({
      nome: 'Aluguel',
      tipo: 'DESPESA',
      valor: '-1500.00',
      contaId: 'c-1',
      categoriaId: null,
      frequencia: 'MENSAL',
      mesDoAno: null,
      regra: { tipo: 'DIA_FIXO', numero: 10 },
      inicio: '2027-01',
    });
  });

  it('receita positiva, anual com o mês e último dia sem número', () => {
    expect(
      paraDadosDaApi({
        ...valido,
        tipo: 'RECEITA',
        frequencia: 'ANUAL',
        mesDoAno: '3',
        tipoRegra: 'ULTIMO_DIA',
        numeroRegra: '10',
      }),
    ).toMatchObject({
      valor: '1500.00',
      mesDoAno: 3,
      regra: { tipo: 'ULTIMO_DIA', numero: null },
    });
  });
});
