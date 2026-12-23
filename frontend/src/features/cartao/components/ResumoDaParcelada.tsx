import {
  estaIncluida,
  oQueFalta,
  primeiraFatura,
  type CamposDaParcelada,
  type FaturaAtual,
} from '@/features/cartao/lib/esquemasParcelada';
import { resumoDaParcelada, textoDeNadaACriar } from '@/features/cartao/lib/textosFatura';

type Props = { valores: CamposDaParcelada; atual: FaturaAtual };

/** O que o app vai criar, enquanto a pessoa digita. O valor da parcela é o que ela confere com o app do banco. */
export function ResumoDaParcelada({ valores, atual }: Props) {
  const incluida = estaIncluida(atual, valores);
  const falta = oQueFalta(valores, incluida);
  if (!falta) return null;
  if (falta.faltam === 0) {
    return (
      <p role="status" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
        {textoDeNadaACriar(atual.mes)}
      </p>
    );
  }
  return (
    <div role="status" className="space-y-1 rounded-campo bg-marca-fundo p-3 text-sm text-marca">
      <p className="font-medium">{resumoDaParcelada(falta, primeiraFatura(atual.mes, incluida))}</p>
      <p>Se o banco mostrar outro valor, confira o total da compra.</p>
    </div>
  );
}
