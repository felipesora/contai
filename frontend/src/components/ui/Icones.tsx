const PROPS_ICONE = {
  width: 18,
  height: 18,
  viewBox: '0 0 24 24',
  fill: 'none',
  stroke: 'currentColor',
  strokeWidth: 2,
  strokeLinecap: 'round',
  strokeLinejoin: 'round',
  'aria-hidden': true,
} as const;

export function IconeEditar() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}

export function IconeExcluir() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M3 6h18" />
      <path d="M8 6V4h8v2" />
      <path d="M19 6l-1 14H6L5 6" />
      <path d="M10 11v6M14 11v6" />
    </svg>
  );
}

/** Parar algo que se repete: um quadrado dentro do círculo. */
export function IconeEncerrar() {
  return (
    <svg {...PROPS_ICONE}>
      <circle cx="12" cy="12" r="9" />
      <path d="M9 9h6v6H9z" />
    </svg>
  );
}

export function IconeArquivar() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M3 4h18v4H3z" />
      <path d="M5 8v12h14V8" />
      <path d="M10 12h4" />
    </svg>
  );
}

export function IconePessoa() {
  return (
    <svg {...PROPS_ICONE}>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21a8 8 0 0 1 16 0" />
    </svg>
  );
}
