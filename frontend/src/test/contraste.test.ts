import css from '@/index.css?raw';

/** Lê as cores hexadecimais de um bloco do index.css. */
function cores(seletor: string): Record<string, string> {
  const inicio = css.indexOf(`${seletor} {`);
  const bloco = css.slice(inicio, css.indexOf('\n}', inicio));
  return Object.fromEntries(
    [...bloco.matchAll(/--color-([\w-]+): (#[0-9a-f]{6});/g)].map(([, nome, cor]) => [nome, cor]),
  );
}

function luminancia(cor: string) {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const canal = parseInt(cor.slice(i, i + 2), 16) / 255;
    return canal <= 0.04045 ? canal / 12.92 : ((canal + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contraste(a: string, b: string) {
  const [maior, menor] = [luminancia(a), luminancia(b)].sort((x, y) => y - x);
  return (maior + 0.05) / (menor + 0.05);
}

const claro = { ...cores('@theme'), branco: '#ffffff' };
const escuro = { ...claro, ...cores(':root.escuro') };

const TEXTO_E_FUNDOS: Record<string, string[]> = {
  texto: ['fundo', 'superficie', 'marca-fundo', 'borda', 'trilho'],
  'texto-suave': ['fundo', 'superficie', 'marca-fundo', 'erro-fundo', 'alerta-fundo'],
  marca: ['fundo', 'superficie', 'marca-fundo', 'borda'],
  erro: ['fundo', 'superficie', 'erro-fundo'],
  sucesso: ['fundo', 'superficie', 'sucesso-fundo'],
  alerta: ['fundo', 'superficie', 'alerta-fundo'],
  branco: [
    'botao',
    'botao-escuro',
    'perigo',
    'petroleo',
    'erro-escuro',
    'menu',
    'aviso',
    ...Object.keys(claro).filter((nome) => nome.startsWith('cat-')),
  ],
  'menu-texto': ['menu'],
  'destaque-texto': ['destaque', 'destaque-claro'],
  'marca-clara': ['petroleo'],
  'marca-suave': ['petroleo'],
  'erro-no-petroleo': ['petroleo'],
  'sucesso-no-petroleo': ['petroleo'],
  'erro-escuro-texto': ['erro-escuro'],
};
const PARES = Object.entries(TEXTO_E_FUNDOS).flatMap(([texto, fundos]) =>
  fundos.map((fundo) => [texto, fundo] as const),
);

describe.each([
  ['claro', claro],
  ['escuro', escuro],
])('contraste do tema %s', (_, tema: Record<string, string>) => {
  it.each(PARES)('%s sobre %s tem pelo menos 4,5:1', (texto, fundo) => {
    expect(contraste(tema[texto], tema[fundo])).toBeGreaterThanOrEqual(4.5);
  });

  it('o foco no menu, em coral, tem pelo menos 3:1', () => {
    expect(contraste(tema.destaque, tema.menu)).toBeGreaterThanOrEqual(3);
  });
});
