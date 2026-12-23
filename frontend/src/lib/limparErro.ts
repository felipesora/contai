/**
 * Tira da tela a recusa da API quando a pessoa muda o formulário: ela fala do que foi enviado, e não do que está
 * digitado agora.
 */
export const limparErro =
  (...escritas: { isError: boolean; reset: () => void }[]) =>
  () => {
    for (const escrita of escritas) if (escrita.isError) escrita.reset();
  };
