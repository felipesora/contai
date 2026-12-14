import { useEffect, useId, useRef, type ReactNode } from 'react';
import { Alerta } from './Alerta';
import { Botao } from './Botao';

type Props = {
  titulo: string;
  children: ReactNode;
  textoConfirmar: string;
  perigo?: boolean;
  confirmando: boolean;
  erro?: string;
  aoConfirmar: () => void;
  aoCancelar: () => void;
};

export function DialogoConfirmacao({
  titulo,
  children,
  textoConfirmar,
  perigo = false,
  confirmando,
  erro,
  aoConfirmar,
  aoCancelar,
}: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const idTitulo = useId();

  useEffect(() => {
    const dialogo = ref.current;
    if (dialogo && !dialogo.open) dialogo.showModal();
    return () => dialogo?.close();
  }, []);

  return (
    <dialog
      ref={ref}
      aria-labelledby={idTitulo}
      onCancel={(evento) => {
        evento.preventDefault();
        aoCancelar();
      }}
      className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl bg-superficie p-6 text-texto shadow-xl backdrop:bg-texto/50"
    >
      <h2 id={idTitulo} className="text-xl font-bold">
        {titulo}
      </h2>
      <div className="mt-3 leading-relaxed text-texto-suave">{children}</div>
      {erro && (
        <div className="mt-4">
          <Alerta tipo="erro">{erro}</Alerta>
        </div>
      )}
      <div className="mt-6 flex flex-col-reverse gap-3 sm:flex-row">
        <Botao variante="secundario" onClick={aoCancelar} disabled={confirmando}>
          Cancelar
        </Botao>
        <Botao
          variante={perigo ? 'perigo' : 'primario'}
          onClick={aoConfirmar}
          carregando={confirmando}
          textoCarregando="Aguarde…"
        >
          {textoConfirmar}
        </Botao>
      </div>
    </dialog>
  );
}
