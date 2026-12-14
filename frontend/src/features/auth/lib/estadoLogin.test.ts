import { lerEstadoLogin } from './estadoLogin';

describe('lerEstadoLogin', () => {
  it('lê aviso e caminho de volta', () => {
    expect(lerEstadoLogin({ aviso: 'Conta criada.', voltarPara: '/contas?mes=2026-12' })).toEqual({
      aviso: 'Conta criada.',
      voltarPara: '/contas?mes=2026-12',
    });
  });

  it('ignora state que não é objeto', () => {
    expect(lerEstadoLogin(null)).toEqual({});
    expect(lerEstadoLogin('texto')).toEqual({});
  });

  it('ignora campos com tipo errado', () => {
    expect(lerEstadoLogin({ aviso: 42, voltarPara: ['/'] })).toEqual({
      aviso: undefined,
      voltarPara: undefined,
    });
  });

  it('só aceita caminho interno para voltar', () => {
    expect(lerEstadoLogin({ voltarPara: '//site-malicioso.com' }).voltarPara).toBeUndefined();
    expect(lerEstadoLogin({ voltarPara: 'https://site.com' }).voltarPara).toBeUndefined();
  });
});
