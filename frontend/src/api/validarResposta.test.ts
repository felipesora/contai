import { z } from 'zod';
import { RespostaInesperadaError, validarResposta } from './validarResposta';

const esquema = z.object({ id: z.string() });

describe('validarResposta', () => {
  it('devolve os dados quando o formato confere', () => {
    expect(validarResposta(esquema, { id: '1' })).toEqual({ id: '1' });
  });

  it('lança RespostaInesperadaError quando o formato não confere', () => {
    expect(() => validarResposta(esquema, { id: 1 })).toThrow(RespostaInesperadaError);
  });
});
