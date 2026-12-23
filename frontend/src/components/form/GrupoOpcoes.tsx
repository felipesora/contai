import { useId } from 'react';
import type { UseFormRegisterReturn } from 'react-hook-form';

type Opcao<T extends string> = { valor: T; rotulo: string };

/** Dentro de um formulário do React Hook Form (`registro`) ou controlado pela tela (`valor` e `aoMudar`). */
type Props<T extends string> = {
  legenda: string;
  opcoes: Opcao<T>[];
  dica?: string;
  erro?: string;
} & (
  | { registro: UseFormRegisterReturn; valor?: never; aoMudar?: never }
  | { registro?: never; valor: T; aoMudar: (valor: T) => void }
);

/**
 * Rádios lado a lado, com cara de botões de alternância. Cada rótulo fica numa linha só: sem espaço, o botão inteiro
 * desce para a linha de baixo, em vez de o texto quebrar espremido.
 */
export function GrupoOpcoes<T extends string>({
  legenda,
  opcoes,
  dica,
  erro,
  registro,
  valor,
  aoMudar,
}: Props<T>) {
  const nome = useId();
  const idErro = `${nome}-erro`;
  const idDica = `${nome}-dica`;
  const descricoes = [dica && idDica, erro && idErro].filter(Boolean).join(' ');
  return (
    <fieldset
      className="flex flex-col gap-2"
      aria-invalid={erro ? true : undefined}
      aria-describedby={descricoes || undefined}
    >
      <legend className="mb-2 text-sm font-semibold">{legenda}</legend>
      <div className="flex flex-wrap gap-2">
        {opcoes.map((opcao) => (
          <label
            key={opcao.valor}
            className="relative flex h-11 min-w-24 flex-auto cursor-pointer whitespace-nowrap items-center justify-center rounded-campo border border-borda bg-superficie px-3 text-sm font-semibold has-checked:border-botao has-checked:bg-botao has-checked:text-white has-focus-visible:ring-3 has-focus-visible:ring-marca/30"
          >
            <input
              type="radio"
              value={opcao.valor}
              className="sr-only"
              {...(registro ?? {
                name: nome,
                checked: valor === opcao.valor,
                onChange: () => aoMudar?.(opcao.valor),
              })}
            />
            {opcao.rotulo}
          </label>
        ))}
      </div>
      {dica && (
        <p id={idDica} className="text-sm text-texto-suave">
          {dica}
        </p>
      )}
      {erro && (
        <p id={idErro} className="text-sm text-erro">
          {erro}
        </p>
      )}
    </fieldset>
  );
}
