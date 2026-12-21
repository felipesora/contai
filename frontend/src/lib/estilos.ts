/** Link com cara de botão, para as ações do cabeçalho. */
export const ESTILO_LINK_BOTAO =
  'inline-flex h-11 items-center rounded-campo px-4 text-sm font-semibold transition-colors';
export const LINK_PRIMARIO = `${ESTILO_LINK_BOTAO} bg-botao text-white hover:bg-botao-escuro`;
export const LINK_SECUNDARIO = `${ESTILO_LINK_BOTAO} bg-marca-fundo text-marca hover:bg-borda`;

/** Classe dos botões de ação de cada linha, sempre visíveis para funcionar no celular. */
export const ACAO_DA_LINHA =
  'inline-flex size-11 items-center justify-center rounded-campo text-texto-suave transition-colors hover:bg-trilho hover:text-texto';

/** Item do menu lateral, que é escuro nos dois temas. O `group/item` é o que mostra o nome com o menu recolhido. */
export const ESTILO_ITEM_DO_MENU =
  'group/item flex min-h-11 w-full items-center gap-3 rounded-xl px-3 text-left text-sm font-medium hover:bg-menu-ativo hover:text-white focus-visible:outline-destaque';

/** A caixa dos diálogos (`<dialog>`), com o fundo da tela escurecido. */
export const ESTILO_DIALOGO =
  'm-auto w-[calc(100%-2rem)] max-w-md rounded-card bg-superficie p-6 text-texto shadow-xl backdrop:bg-veu';
