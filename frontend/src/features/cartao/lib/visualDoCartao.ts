import { normalizarTexto } from '@/lib/texto';

/** As duas formas de fundo de cada desenho, num viewBox de 342 x 216 (a proporção de um cartão). */
export const FORMAS = {
  circulos: [
    'M196 150a118 118 0 1 0 236 0a118 118 0 1 0-236 0Z',
    'M256 150a70 70 0 1 0 140 0a70 70 0 1 0-140 0Z',
  ],
  bloco: ['M176 62Q176 30 208 30H380V260H176Z', 'M246 112Q246 90 268 90H380V260H246Z'],
  ondas: ['M0 158C80 100 170 206 342 96V216H0Z', 'M0 194C100 140 200 224 342 146V216H0Z'],
  faixas: ['M226 0H342V216H106Z', 'M292 0H342V216H172Z'],
  losangos: ['M150 108L260-2L370 108L260 218Z', 'M205 108L260 53L315 108L260 163Z'],
} as const;

export type VisualDoCartao = {
  fundo: string;
  /** A cor dos textos: branca ou escura, a que tem contraste no fundo. */
  tinta: string;
  cor1: string;
  cor2: string;
  desenho: keyof typeof FORMAS;
};

/** Cores aproximadas das marcas. As chaves ficam sem acento e em minúsculas. */
const BANCOS: (VisualDoCartao & { chaves: string[] })[] = [
  {
    chaves: ['nubank', 'nu', 'roxinho'],
    fundo: '#820ad1',
    tinta: '#ffffff',
    cor1: '#9a2ee2',
    cor2: '#6a06ad',
    desenho: 'circulos',
  },
  {
    chaves: ['itau', 'itaucard'],
    fundo: '#ec7000',
    tinta: '#0b1c4d',
    cor1: '#f58a1f',
    cor2: '#ffa23f',
    desenho: 'bloco',
  },
  {
    chaves: ['bradesco'],
    fundo: '#cc092f',
    tinta: '#ffffff',
    cor1: '#b00a4b',
    cor2: '#8f0c5a',
    desenho: 'ondas',
  },
  {
    chaves: ['santander'],
    fundo: '#e00000',
    tinta: '#ffffff',
    cor1: '#c40000',
    cor2: '#a80000',
    desenho: 'faixas',
  },
  {
    chaves: ['inter'],
    fundo: '#ff7a00',
    tinta: '#2b1200',
    cor1: '#ff9330',
    cor2: '#ffac5c',
    desenho: 'faixas',
  },
  {
    chaves: ['banco do brasil', 'bb', 'ourocard'],
    fundo: '#fcea10',
    tinta: '#0a2f7a',
    cor1: '#ffdc00',
    cor2: '#f7c900',
    desenho: 'losangos',
  },
  {
    chaves: ['caixa', 'cef'],
    fundo: '#005ca9',
    tinta: '#ffffff',
    cor1: '#0a4f8c',
    cor2: '#b35a00',
    desenho: 'faixas',
  },
  {
    chaves: ['c6'],
    fundo: '#1f1f21',
    tinta: '#ffffff',
    cor1: '#2c2c2f',
    cor2: '#3a3a3e',
    desenho: 'faixas',
  },
  {
    chaves: ['mercado pago'],
    fundo: '#00b1ea',
    tinta: '#0a1f4d',
    cor1: '#33c4f2',
    cor2: '#6ad6f7',
    desenho: 'ondas',
  },
  {
    chaves: ['picpay'],
    fundo: '#21c25e',
    tinta: '#04260f',
    cor1: '#43d179',
    cor2: '#6cdf97',
    desenho: 'bloco',
  },
  {
    chaves: ['neon'],
    fundo: '#00dff0',
    tinta: '#00323a',
    cor1: '#45eaf6',
    cor2: '#86f2fa',
    desenho: 'circulos',
  },
  {
    chaves: ['btg'],
    fundo: '#0b2147',
    tinta: '#ffffff',
    cor1: '#12315f',
    cor2: '#1c4380',
    desenho: 'bloco',
  },
  {
    chaves: ['xp'],
    fundo: '#0d0d0d',
    tinta: '#ffffff',
    cor1: '#1d1d1d',
    cor2: '#574b00',
    desenho: 'losangos',
  },
  {
    chaves: ['sicredi'],
    fundo: '#3fa535',
    tinta: '#06210a',
    cor1: '#58b84e',
    cor2: '#7acb70',
    desenho: 'ondas',
  },
  {
    chaves: ['sicoob'],
    fundo: '#003641',
    tinta: '#ffffff',
    cor1: '#004b57',
    cor2: '#00737a',
    desenho: 'losangos',
  },
];

/** O petróleo do ContAI, para nome que não é de banco. */
export const VISUAL_PADRAO: VisualDoCartao = {
  fundo: '#0f4c5c',
  tinta: '#ffffff',
  cor1: '#17606f',
  cor2: '#0b3944',
  desenho: 'circulos',
};

/**
 * O visual pelo nome do cartão. Só vale palavra inteira, para "Internacional" não virar Inter; com dois bancos no
 * nome, ganha o que aparece primeiro.
 */
export function visualDoCartao(nome: string): VisualDoCartao {
  const texto = ` ${normalizarTexto(nome)
    .replace(/[^a-z0-9]+/g, ' ')
    .trim()} `;
  let achado = VISUAL_PADRAO;
  let menorPosicao = Infinity;
  for (const { chaves, ...visual } of BANCOS) {
    for (const chave of chaves) {
      const posicao = texto.indexOf(` ${chave} `);
      if (posicao >= 0 && posicao < menorPosicao) {
        menorPosicao = posicao;
        achado = visual;
      }
    }
  }
  return achado;
}
