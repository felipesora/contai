import type { UseFormRegisterReturn } from 'react-hook-form';
import { Campo } from '@/components/form/Campo';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import type { useFaturasEmAberto } from '@/features/cartao/hooks/useFaturasEmAberto';
import {
  ajusteDoCartao,
  previaDaFatura,
  type RegraEscolhida,
} from '@/features/cartao/lib/textosCartao';
import { formatarData } from '@/lib/formatadores';
import type { Mes } from '@/lib/mes';

type Props = {
  datas: ReturnType<typeof useFaturasEmAberto>;
  /** Na criação, pergunta quanto já tem em cada fatura. */
  comValores: boolean;
  registrar: (mes: Mes) => UseFormRegisterReturn;
  erroDo: (mes: Mes) => string | undefined;
  /** O que está escolhido no formulário, para a prévia dizer o modo. */
  regras: { fechamento: RegraEscolhida; vencimento: RegraEscolhida };
};

/**
 * As datas que as regras escolhidas dão e, na criação, o que já existe em cada fatura em aberto. As datas vêm do
 * backend, que sabe os feriados (ADR 0025).
 */
export function FaturasDoCadastro({ datas, comValores, registrar, erroDo, regras }: Props) {
  if (datas.isError) {
    return (
      <div role="status" className="space-y-1 text-sm text-alerta">
        <p>
          Não foi possível buscar as datas das faturas.
          {comValores && ' Se salvar agora, o cartão começa sem o que já tem em cada uma.'}
        </p>
        <button type="button" className="font-semibold underline" onClick={() => datas.refetch()}>
          Buscar de novo
        </button>
      </div>
    );
  }
  if (!datas.data) return null;

  const aberta = datas.data.find((f) => f.situacao === 'ABERTA');
  return (
    <>
      {aberta && (
        <div
          role="status"
          className="space-y-1 rounded-campo bg-marca-fundo p-3 text-sm text-marca"
        >
          <p className="font-semibold">
            {previaDaFatura(aberta, regras.fechamento, regras.vencimento)}
          </p>
          <p>{ajusteDoCartao(regras.fechamento.tipo)}</p>
        </div>
      )}
      {comValores &&
        datas.data.map((fatura) => (
          <ValorDaFatura
            key={fatura.mesReferencia}
            fatura={fatura}
            registro={registrar(fatura.mesReferencia)}
            erro={erroDo(fatura.mesReferencia)}
          />
        ))}
    </>
  );
}

function ValorDaFatura({
  fatura,
  registro,
  erro,
}: {
  fatura: FaturaEmAberto;
  registro: UseFormRegisterReturn;
  erro?: string;
}) {
  const fechada = fatura.situacao === 'FECHADA';
  return (
    <fieldset className="rounded-campo border border-borda p-4">
      <legend className="px-1 text-sm font-semibold">
        {fechada ? 'Fatura fechada' : 'Fatura atual, ainda aberta'}
      </legend>
      <p className="mb-3 text-sm text-texto-suave">
        {fechada
          ? `Fechou em ${formatarData(fatura.fechamento)} e vence em ${formatarData(fatura.vencimento)}.`
          : `Recebe as compras até fechar, em ${formatarData(fatura.fechamento)}.`}
      </p>
      <Campo
        rotulo="Quanto já tem nessa fatura?"
        inputMode="decimal"
        dica={
          fechada
            ? 'O total da fatura. Se você já pagou, deixe zero.'
            : 'O total de agora no app do banco, com as parcelas deste mês.'
        }
        erro={erro}
        // Começa em zero: selecionar tudo deixa digitar por cima
        onFocus={(evento) => evento.target.select()}
        {...registro}
      />
    </fieldset>
  );
}
