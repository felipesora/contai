import { useId, type ComponentProps, type ReactNode } from 'react';

type Props = ComponentProps<'input'> & {
  rotulo: string;
  erro?: string;
  dica?: string;
  acaoDoRotulo?: ReactNode;
  /** Botão dentro do campo, à direita (ex.: mostrar senha). */
  acaoNoCampo?: ReactNode;
};

export function Campo({
  rotulo,
  erro,
  dica,
  acaoDoRotulo,
  acaoNoCampo,
  className,
  ...input
}: Props) {
  const id = useId();
  const idDescricao = `${id}-descricao`;
  const descricao = erro ?? dica;

  // text-base (16px): abaixo disso o Safari do iPhone dá zoom ao focar o campo.
  // Na data, sem o appearance-none o Safari do iPhone usa uma largura mínima própria, e o campo pode passar da tela.
  const campo = (
    <input
      id={id}
      aria-invalid={erro ? true : undefined}
      aria-describedby={descricao ? idDescricao : undefined}
      // As sugestões do navegador atrapalham em valor e descrição; login e senha passam o seu e ganham deste
      autoComplete="off"
      className={`h-11.5 w-full min-w-0 rounded-campo border border-borda bg-superficie px-3.5 text-base text-texto placeholder:text-texto-suave focus:border-marca focus:ring-3 focus:ring-marca/15 focus:outline-none aria-invalid:border-erro ${input.type === 'date' ? 'appearance-none [&::-webkit-date-and-time-value]:text-left' : ''} ${acaoNoCampo ? 'pr-13' : ''} ${className ?? ''}`}
      {...input}
    />
  );

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-baseline justify-between">
        <label htmlFor={id} className="text-sm font-semibold">
          {rotulo}
        </label>
        {acaoDoRotulo}
      </div>
      {acaoNoCampo ? (
        <div className="relative">
          {campo}
          <div className="absolute inset-y-0 right-1 flex items-center">{acaoNoCampo}</div>
        </div>
      ) : (
        campo
      )}
      {descricao && (
        <p id={idDescricao} className={`text-sm ${erro ? 'text-erro' : 'text-texto-suave'}`}>
          {descricao}
        </p>
      )}
    </div>
  );
}
