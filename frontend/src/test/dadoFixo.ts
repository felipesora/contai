import { screen, within } from '@testing-library/react';

/** O valor de um DadoFixo, pelo rótulo. Falha se o rótulo for de um campo. */
export function dadoFixo(rotulo: string, dentroDe?: HTMLElement) {
  const onde = dentroDe ? within(dentroDe) : screen;
  return onde.getByText(rotulo, { selector: 'dt' }).nextElementSibling as HTMLElement;
}
