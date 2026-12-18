import { useId } from 'react';
import type { UseFormRegisterReturn } from 'react-hook-form';

type Opcao<T extends string> = { valor: T; rotulo: string };

/** Dentro de um formulário do React Hook Form (`registro`) ou controlado pela tela (`valor` e `aoMudar`). */
type Props<T extends string> = { legenda: string; opcoes: Opcao<T>[] } & (
  | { registro: UseFormRegisterReturn; valor?: never; aoMudar?: never }
  | { registro?: never; valor: T; aoMudar: (valor: T) => void }
);

/** Rádios lado a lado, com cara de botões de alternância. */
export function GrupoOpcoes<T extends string>({
  legenda,
  opcoes,
  registro,
  valor,
  aoMudar,
}: Props<T>) {
  const nome = useId();
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-2 text-sm font-semibold">{legenda}</legend>
      <div className="flex flex-wrap gap-2">
        {opcoes.map((opcao) => (
          <label
            key={opcao.valor}
            className="flex h-11 min-w-24 flex-1 cursor-pointer items-center justify-center rounded-campo border border-borda bg-superficie px-3 text-sm font-semibold has-checked:border-marca has-checked:bg-marca/10 has-checked:text-marca"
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
    </fieldset>
  );
}
