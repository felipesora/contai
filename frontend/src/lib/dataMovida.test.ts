import { describe, expect, it } from 'vitest';
import { motivoDaDataMovida } from '@/lib/dataMovida';

describe('motivoDaDataMovida', () => {
  it('diz que o dia era domingo', () => {
    expect(motivoDaDataMovida('2027-01-10')).toBe('10/01/2027 é domingo');
  });

  it('diz que o dia era sábado', () => {
    expect(motivoDaDataMovida('2027-01-09')).toBe('09/01/2027 é sábado');
  });

  it('num dia de semana, foi feriado', () => {
    expect(motivoDaDataMovida('2027-01-01')).toBe('01/01/2027 é feriado');
  });
});
