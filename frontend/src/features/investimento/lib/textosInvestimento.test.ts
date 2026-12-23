import { produtoFalso } from '@/features/investimento/test/backendInvestimentos';
import { estaDesatualizado, quandoAtualizou, tipoEInstituicao } from './textosInvestimento';

const HOJE = '2026-12-23';

describe('quandoAtualizou', () => {
  it.each([
    { em: null, texto: 'Valor ainda não atualizado' },
    { em: '2026-12-23', texto: 'Atualizado em 23/12/2026, hoje' },
    { em: '2026-12-22', texto: 'Atualizado em 22/12/2026, ontem' },
    { em: '2026-12-20', texto: 'Atualizado em 20/12/2026, há 3 dias' },
  ])('$em: $texto', ({ em, texto }) => {
    expect(quandoAtualizou(em, HOJE)).toBe(texto);
  });
});

describe('estaDesatualizado', () => {
  it.each([
    { caso: '30 dias', dados: { atualizadoEm: '2026-11-23' }, esperado: false },
    { caso: '31 dias', dados: { atualizadoEm: '2026-11-22' }, esperado: true },
    {
      caso: '31 dias e negativo',
      dados: { atualizadoEm: '2026-11-22', valorAtual: '-1.00' },
      esperado: true,
    },
    {
      caso: '31 dias e zerado',
      dados: { atualizadoEm: '2026-11-22', valorAtual: '0.00' },
      esperado: false,
    },
    {
      caso: '31 dias e arquivado',
      dados: { atualizadoEm: '2026-11-22', arquivado: true },
      esperado: false,
    },
    { caso: 'nunca atualizado', dados: { atualizadoEm: null }, esperado: false },
  ])('$caso: $esperado', ({ dados, esperado }) => {
    expect(estaDesatualizado(produtoFalso(dados), HOJE)).toBe(esperado);
  });
});

it('sem instituição, fica só o tipo', () => {
  expect(tipoEInstituicao(produtoFalso())).toBe('CDB · Nubank');
  expect(tipoEInstituicao(produtoFalso({ instituicao: null }))).toBe('CDB');
});
