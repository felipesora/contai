import { useId, type ComponentProps } from 'react';

type Opcao = { valor: string; rotulo: string };

type Props = ComponentProps<'select'> & {
  rotulo: string;
  opcoes: Opcao[];
  erro?: string;
  dica?: string;
};

/** Mesmo visual e acessibilidade do {@link Campo}, para listas de opções. */
export function CampoSelecao({ rotulo, opcoes, erro, dica, ...select }: Props) {
  const id = useId();
  const idDescricao = `${id}-descricao`;
  const descricao = erro ?? dica;

  return (
    <div className="flex flex-col gap-2">
      <label htmlFor={id} className="text-sm font-semibold">
        {rotulo}
      </label>
      <select
        id={id}
        aria-invalid={erro ? true : undefined}
        aria-describedby={descricao ? idDescricao : undefined}
        className="h-11.5 rounded-campo border border-borda bg-superficie px-3.5 text-base text-texto focus:border-marca focus:ring-3 focus:ring-marca/15 focus:outline-none aria-invalid:border-erro"
        {...select}
      >
        {opcoes.map((opcao) => (
          <option key={opcao.valor} value={opcao.valor}>
            {opcao.rotulo}
          </option>
        ))}
      </select>
      {descricao && (
        <p id={idDescricao} className={`text-sm ${erro ? 'text-erro' : 'text-texto-suave'}`}>
          {descricao}
        </p>
      )}
    </div>
  );
}
