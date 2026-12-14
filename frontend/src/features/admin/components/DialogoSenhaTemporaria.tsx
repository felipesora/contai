import { useEffect, useId, useRef, useState } from 'react';
import { Alerta } from '@/components/ui/Alerta';
import { Botao } from '@/components/ui/Botao';

type Props = {
  nome: string;
  senha: string;
  aoFechar: () => void;
};

type EstadoCopia = 'nada' | 'copiada' | 'falhou';

/**
 * Mostra a senha temporária uma única vez. Esc não fecha (evita perder a senha sem querer):
 * só o botão "Fechar", depois de o ADMIN copiar ou anotar.
 */
export function DialogoSenhaTemporaria({ nome, senha, aoFechar }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const idTitulo = useId();
  const [copia, setCopia] = useState<EstadoCopia>('nada');

  useEffect(() => {
    const dialogo = ref.current;
    if (dialogo && !dialogo.open) dialogo.showModal();
    return () => dialogo?.close();
  }, []);

  async function copiar() {
    try {
      // navigator.clipboard só existe em contexto seguro (HTTPS ou localhost).
      await navigator.clipboard.writeText(senha);
      setCopia('copiada');
    } catch {
      setCopia('falhou');
    }
  }

  return (
    <dialog
      ref={ref}
      aria-labelledby={idTitulo}
      onCancel={(evento) => evento.preventDefault()}
      className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl bg-superficie p-6 text-texto shadow-xl backdrop:bg-texto/50"
    >
      <h2 id={idTitulo} className="text-xl font-bold">
        Senha temporária de {nome}
      </h2>
      <p className="mt-3 leading-relaxed text-texto-suave">
        Esta senha não será mostrada de novo. Envie para {nome} por um canal seguro; no primeiro
        login será preciso trocá-la.
      </p>

      <p
        aria-label="Senha temporária"
        className="mt-4 rounded-campo border border-borda bg-fundo p-3 font-mono text-sm break-all select-all"
      >
        {senha}
      </p>

      {copia === 'copiada' && (
        <div className="mt-3">
          <Alerta tipo="sucesso">Senha copiada.</Alerta>
        </div>
      )}
      {copia === 'falhou' && (
        <div className="mt-3">
          <Alerta tipo="erro">
            Não foi possível copiar. Selecione a senha e copie manualmente.
          </Alerta>
        </div>
      )}

      <div className="mt-6 flex flex-col-reverse gap-3 sm:flex-row">
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
        <Botao onClick={copiar}>Copiar senha</Botao>
      </div>
    </dialog>
  );
}
