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

export function IconeSol() {
  return (
    <svg {...PROPS_ICONE}>
      <circle cx="12" cy="12" r="4" />
      <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
    </svg>
  );
}

export function IconeLua() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M20.5 14.5A8.5 8.5 0 0 1 9.5 3.5a8.5 8.5 0 1 0 11 11Z" />
    </svg>
  );
}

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
    <svg {...PROPS_ICONE} width={20} height={20} className="shrink-0">
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21a8 8 0 0 1 16 0" />
    </svg>
  );
}

/** Os do menu, das categorias e dos botões grandes: um traço só, um pouco maiores que os de ação. */
export function IconeDeTraco({ d }: { d: string }) {
  return (
    <svg {...PROPS_ICONE} width={20} height={20} className="shrink-0">
      <path d={d} />
    </svg>
  );
}

export function IconePainel() {
  return <IconeDeTraco d="M4 4h7v8H4zM13 4h7v5h-7zM13 12h7v8h-7zM4 15h7v5H4z" />;
}

export function IconeLancamentos() {
  return <IconeDeTraco d="M8 4v15M4 15l4 4 4-4M16 20V5M12 9l4-4 4 4" />;
}

export function IconeRecorrencias() {
  return (
    <IconeDeTraco d="M4 11a8 8 0 0 1 14-4l2 2M20 4v5h-5M20 13a8 8 0 0 1-14 4l-2-2M4 20v-5h5" />
  );
}

export function IconePossoComprar() {
  return <IconeDeTraco d="M5 8h14l-1 12H6zM9 8V7a3 3 0 0 1 6 0v1M9.5 14l2 2 3.5-3.5" />;
}

export function IconeContas() {
  return <IconeDeTraco d="M3 9l9-5 9 5zM5 9v9M10 9v9M14 9v9M19 9v9M3 20h18" />;
}

export function IconeCartoes() {
  return <IconeDeTraco d="M3 6h18v12H3zM3 10h18M7 15h3" />;
}

export function IconeInvestimentos() {
  return <IconeDeTraco d="M4 17l5-5 4 3 7-8M15 7h5v5" />;
}

export function IconeCategorias() {
  return <IconeDeTraco d="M4 4h8l8 8-8 8-8-8zM8 8h.01" />;
}

export function IconeAdministracao() {
  return (
    <IconeDeTraco d="M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7M2.5 20c0-4 3-6 6.500-6s6.500 2 6.500 6M16 4.500a3.500 3.500 0 0 1 0 6M18 14.500c2 .8 3.500 2.500 3.500 5.500" />
  );
}

export function IconeMais() {
  return <IconeDeTraco d="M5 12h.01M12 12h.01M19 12h.01" />;
}

export function IconeAdicionar() {
  return <IconeDeTraco d="M12 5v14M5 12h14" />;
}

export function IconeRecolherMenu() {
  return <IconeDeTraco d="M20 5v14M15 12H4M9 7l-5 5 5 5" />;
}

export function IconeExpandirMenu() {
  return <IconeDeTraco d="M4 5v14M9 12h11M15 7l5 5-5 5" />;
}

export function IconeAnterior() {
  return <IconeDeTraco d="M15 5l-7 7 7 7" />;
}

export function IconeProximo() {
  return <IconeDeTraco d="M9 5l7 7-7 7" />;
}

export function IconeFechar() {
  return <IconeDeTraco d="M6 6l12 12M18 6L6 18" />;
}

export function IconeConfiguracoes() {
  return (
    <IconeDeTraco d="M10.4 2.1L13.6 2.1L13.6 4.9A7.3 7.3 0 0 1 15.9 5.8L17.9 3.9L20.1 6.1L18.2 8.1A7.3 7.3 0 0 1 19.1 10.4L21.9 10.4L21.9 13.6L19.1 13.6A7.3 7.3 0 0 1 18.2 15.9L20.1 17.9L17.9 20.1L15.9 18.2A7.3 7.3 0 0 1 13.6 19.1L13.6 21.9L10.4 21.9L10.4 19.1A7.3 7.3 0 0 1 8.1 18.2L6.1 20.1L3.9 17.9L5.8 15.9A7.3 7.3 0 0 1 4.9 13.6L2.1 13.6L2.1 10.4L4.9 10.4A7.3 7.3 0 0 1 5.8 8.1L3.9 6.1L6.1 3.9L8.1 5.8A7.3 7.3 0 0 1 10.4 4.9ZM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6" />
  );
}

export function IconeOlho() {
  return (
    <IconeDeTraco d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12ZM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6" />
  );
}

export function IconeOlhoRiscado() {
  return (
    <IconeDeTraco d="M10.6 5.1A10.4 10.4 0 0 1 12 5c6.5 0 10 7 10 7a17.6 17.6 0 0 1-2.2 3.1M6.6 6.6C3.9 8.4 2 12 2 12s3.5 7 10 7a9.7 9.7 0 0 0 5.4-1.6M9.9 9.9a3 3 0 0 0 4.2 4.2M2 2l20 20" />
  );
}
