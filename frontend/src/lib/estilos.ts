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
  'm-auto w-[calc(100%-2rem)] max-w-md overflow-x-hidden rounded-card bg-superficie p-6 text-texto shadow-xl backdrop:bg-veu';

export const GRADE_DE_CARDS = 'grid items-start gap-4 sm:grid-cols-2 xl:grid-cols-3';

/** Num link de uma linha de texto: 44px de altura para o toque, sem mudar o desenho. */
export const AREA_DE_TOQUE =
  'inline-block max-w-full relative before:absolute before:inset-x-0 before:-inset-y-3';

/** Telas de formulário ou de uma coluna só: esticadas na largura toda, os campos ficariam longos demais. */
export const COLUNA_CENTRAL = 'mx-auto max-w-2xl space-y-6';

/** Formulário com um desenho ao lado, como o do cartão. */
export const COLUNA_COM_LATERAL = 'mx-auto max-w-[67.5rem] space-y-6';
