/** Link com cara de botão, para as ações do cabeçalho. */
export const ESTILO_LINK_BOTAO =
  'inline-flex h-10 items-center rounded-xl px-4 text-sm font-semibold transition-colors';
export const LINK_PRIMARIO = `${ESTILO_LINK_BOTAO} bg-botao text-white hover:bg-botao-escuro`;
export const LINK_SECUNDARIO = `${ESTILO_LINK_BOTAO} border border-borda bg-superficie text-texto hover:bg-fundo`;

/** Classe dos botões de ação de cada linha, sempre visíveis para funcionar no celular. */
export const ACAO_DA_LINHA =
  'inline-flex size-10 items-center justify-center rounded-campo text-texto-suave transition-colors hover:bg-fundo hover:text-texto';

/** Item do menu lateral, que é escuro nos dois temas. O `group/item` é o que mostra o nome com o menu recolhido. */
export const ESTILO_ITEM_DO_MENU =
  'group/item flex min-h-11 w-full items-center gap-3 rounded-xl px-3 text-left text-sm font-medium hover:bg-menu-ativo hover:text-white focus-visible:outline-destaque';
