import { Botao } from '@/components/ui/Botao';
import { IconeFechar } from '@/components/ui/Icones';
import { Carteira } from '@/features/painel/components/Carteira';
import type { AparenciaDaCarteira } from '@/features/painel/lib/carteira';

type Props = {
  aparencia: AparenciaDaCarteira;
  texto: string;
  /** Null quando não há o que pagar por aqui. */
  textoDoBotao: string | null;
  aoAgir: () => void;
  aoFechar: () => void;
};

/** Sem borda nem sombra, para não parecer mais um card de números. */
export function CardDaCarteira({ aparencia, texto, textoDoBotao, aoAgir, aoFechar }: Props) {
  return (
    <section
      aria-label="Resumo das contas"
      className="flex min-h-20 items-center gap-3 rounded-card bg-marca-fundo py-2 pr-1.5 pl-3 sm:gap-5 sm:pl-5"
    >
      <Carteira aparencia={aparencia} />
      {/* O botão desce para baixo do texto quando não sobram 170px para o texto ao lado dele */}
      <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-5 gap-y-2">
        <p className="min-w-0 flex-[1_1_170px] text-[0.9375rem] leading-[1.4] font-medium wrap-anywhere sm:text-base sm:leading-[1.4]">
          {texto}
        </p>
        {textoDoBotao !== null && (
          <div className="shrink-0">
            <Botao className="px-4 text-sm whitespace-nowrap" onClick={aoAgir}>
              {textoDoBotao}
            </Botao>
          </div>
        )}
      </div>
      <button
        type="button"
        aria-label="Fechar por hoje"
        onClick={aoFechar}
        className="grid size-11 shrink-0 place-items-center self-start rounded-campo text-texto-suave hover:bg-borda hover:text-texto sm:self-center"
      >
        <IconeFechar />
      </button>
    </section>
  );
}
