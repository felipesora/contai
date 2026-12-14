import { useId, type ComponentProps } from 'react';

type Props = ComponentProps<'input'> & { rotulo: string; erro?: string };

export function Campo({ rotulo, erro, ...input }: Props) {
  const id = useId();
  const idErro = `${id}-erro`;

  return (
    <div className="space-y-1">
      <label htmlFor={id} className="block text-sm font-medium text-slate-700">
        {rotulo}
      </label>
      <input
        id={id}
        aria-invalid={erro ? true : undefined}
        aria-describedby={erro ? idErro : undefined}
        className={`block w-full rounded-md border px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-emerald-600 ${
          erro ? 'border-red-500' : 'border-slate-300'
        }`}
        {...input}
      />
      {erro && (
        <p id={idErro} className="text-sm text-red-600">
          {erro}
        </p>
      )}
    </div>
  );
}