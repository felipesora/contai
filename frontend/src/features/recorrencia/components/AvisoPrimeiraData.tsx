import { formatarMes, type Mes } from '@/lib/mes';
import { usePrimeiraData } from '@/features/recorrencia/hooks/usePrimeiraData';
import { inicioSugerido, textoDaPrimeiraData } from '@/features/recorrencia/lib/primeiraData';
import { LINK_SECUNDARIO } from '@/lib/estilos';

type Props = {
  /** Null com a regra incompleta: aí não busca nem mostra nada. */
  parametros: Record<string, string> | null;
  aoComecarEm: (mes: Mes) => void;
};

/**
 * Abaixo do "Início", na criação: em que dia cai a primeira e, se já passou, como evitar o atrasado. Carregando ou com
 * erro não mostra nada: é só uma ajuda, e não impede de salvar.
 */
export function AvisoPrimeiraData({ parametros, aoComecarEm }: Props) {
  const primeira = usePrimeiraData(parametros);
  if (!parametros || !primeira.isSuccess) return null;

  const resposta = primeira.data;
  return (
    <div className="-mt-2 flex flex-col items-start gap-2">
      <p className="text-sm text-texto-suave">{textoDaPrimeiraData(resposta)}</p>
      {resposta.jaPassou && (
        <button
          type="button"
          className={LINK_SECUNDARIO}
          onClick={() => aoComecarEm(inicioSugerido(resposta))}
        >
          Começar em {formatarMes(inicioSugerido(resposta))}
        </button>
      )}
    </div>
  );
}
