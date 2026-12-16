import type { UseFormRegisterReturn } from 'react-hook-form';

type Props = {
  legenda: string;
  opcoes: { valor: string; rotulo: string }[];
  registro: UseFormRegisterReturn;
};

/** Rádios lado a lado, com cara de botões de alternância. */
export function GrupoOpcoes({ legenda, opcoes, registro }: Props) {
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="mb-2 text-sm font-semibold">{legenda}</legend>
      <div className="flex gap-2">
        {opcoes.map((opcao) => (
          <label
            key={opcao.valor}
            className="flex h-11 flex-1 cursor-pointer items-center justify-center rounded-campo border border-borda bg-superficie text-sm font-semibold has-checked:border-marca has-checked:bg-marca/10 has-checked:text-marca"
          >
            <input type="radio" value={opcao.valor} className="sr-only" {...registro} />
            {opcao.rotulo}
          </label>
        ))}
      </div>
    </fieldset>
  );
}
