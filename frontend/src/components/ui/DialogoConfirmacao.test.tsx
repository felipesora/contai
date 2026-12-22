import { render } from '@testing-library/react';
import { expect, it, vi } from 'vitest';
import { DialogoConfirmacao } from './DialogoConfirmacao';

// O jsdom não devolve o foco: o teste garante a condição para o navegador devolver
it('fecha enquanto ainda está na página, para o foco voltar ao botão que o abriu', () => {
  const naPagina: boolean[] = [];
  const close = vi.spyOn(HTMLDialogElement.prototype, 'close').mockImplementation(function (
    this: HTMLDialogElement,
  ) {
    naPagina.push(this.isConnected);
  });
  const { unmount } = render(
    <DialogoConfirmacao
      titulo="Excluir"
      textoConfirmar="Excluir"
      confirmando={false}
      aoConfirmar={() => {}}
      aoCancelar={() => {}}
    >
      Tem certeza?
    </DialogoConfirmacao>,
  );

  unmount();

  expect(naPagina).toEqual([true]);
  close.mockRestore();
});
