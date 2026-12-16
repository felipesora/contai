/** O que outras telas podem passar para o login pelo state da navegação. */
export type EstadoTelaLogin = { aviso?: string; voltarPara?: string };

function ehObjeto(valor: unknown): valor is Record<string, unknown> {
  return typeof valor === 'object' && valor !== null;
}

function ehCaminhoInterno(valor: unknown): valor is string {
  return typeof valor === 'string' && valor.startsWith('/') && !valor.startsWith('//');
}

export function lerEstadoLogin(state: unknown): EstadoTelaLogin {
  if (!ehObjeto(state)) return {};
  return {
    aviso: typeof state.aviso === 'string' ? state.aviso : undefined,
    voltarPara: ehCaminhoInterno(state.voltarPara) ? state.voltarPara : undefined,
  };
}
