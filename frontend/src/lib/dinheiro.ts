/**
 * Dinheiro no frontend: a API manda e recebe string decimal ("4100.00"), e as contas são feitas em
 * centavos com bigint. `number` é ponto flutuante: 0.1 + 0.2 dá 0.30000000000000004.
 */

/** Valor como a API usa: string decimal com ponto e 2 casas, ex.: "-120.50". */
export type ValorApi = string;

const FORMATO_API = /^(-?)(\d+)(?:\.(\d{1,2}))?$/;

export function paraCentavos(valor: ValorApi): bigint {
  const partes = FORMATO_API.exec(valor);
  if (!partes) throw new Error(`Valor fora do formato da API: ${valor}`);
  const [, sinal, inteiro, decimais = ''] = partes;
  const centavos = BigInt(inteiro) * 100n + BigInt(decimais.padEnd(2, '0'));
  return sinal ? -centavos : centavos;
}

export function deCentavos(centavos: bigint): ValorApi {
  const negativo = centavos < 0n;
  const absoluto = negativo ? -centavos : centavos;
  const inteiro = absoluto / 100n;
  const decimais = String(absoluto % 100n).padStart(2, '0');
  return `${negativo ? '-' : ''}${inteiro}.${decimais}`;
}

export function somar(valores: ValorApi[]): ValorApi {
  return deCentavos(valores.reduce((total, valor) => total + paraCentavos(valor), 0n));
}

export function negar(valor: ValorApi): ValorApi {
  return deCentavos(-paraCentavos(valor));
}

export function ehNegativo(valor: ValorApi): boolean {
  return paraCentavos(valor) < 0n;
}

/** Parcelas de um valor positivo: os centavos que sobram ficam na primeira, igual ao backend (ADR 0027). */
export function dividirEmParcelas(valor: ValorApi, parcelas: number) {
  const total = paraCentavos(valor);
  const demais = total / BigInt(parcelas);
  return {
    primeira: deCentavos(demais + (total % BigInt(parcelas))),
    demais: deCentavos(demais),
  };
}

/** Mesmo limite do NUMERIC(12,2) do banco: até 10 dígitos antes da vírgula. */
const MAXIMO_DIGITOS_INTEIROS = 10;

// "4100", "4100,5", "4100.50"
const SEM_MILHAR = /^(\d+)(?:[.,](\d{1,2}))?$/;
// "4.100", "4.100,50", "1.234.567,89"
const COM_MILHAR = /^(\d{1,3}(?:\.\d{3})+)(?:,(\d{1,2}))?$/;

/**
 * Lê o que a pessoa digitou ("4.100,50", "4100,5", "R$ 10.50") e devolve no formato da API, ou null
 * se não for um valor válido. Ponto seguido de 3 dígitos é separador de milhar; com 1 ou 2 dígitos,
 * é a vírgula decimal digitada com ponto.
 */
export function lerValorDigitado(
  texto: string,
  { permitirNegativo = false }: { permitirNegativo?: boolean } = {},
): ValorApi | null {
  let limpo = texto.replace(/R\$/g, '').replace(/\s/g, '');
  const negativo = limpo.startsWith('-');
  if (negativo) {
    if (!permitirNegativo) return null;
    limpo = limpo.slice(1);
  }

  const partes = SEM_MILHAR.exec(limpo) ?? COM_MILHAR.exec(limpo);
  if (!partes) return null;
  const inteiro = partes[1].replace(/\./g, '').replace(/^0+(?=\d)/, '');
  if (inteiro.length > MAXIMO_DIGITOS_INTEIROS) return null;

  const valor = deCentavos(BigInt(inteiro) * 100n + BigInt((partes[2] ?? '').padEnd(2, '0')));
  return negativo ? negar(valor) : valor;
}

/**
 * Valor da API como a pessoa digitaria, sem sinal: "-1234.50" → "1234,50". Usado ao editar, porque o
 * formulário recebe o valor positivo e o sinal vem do tipo.
 */
export function valorParaDigitar(valor: ValorApi): string {
  const absoluto = ehNegativo(valor) ? negar(valor) : valor;
  return deCentavos(paraCentavos(absoluto)).replace('.', ',');
}
