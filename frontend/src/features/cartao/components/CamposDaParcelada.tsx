import type { UseFormRegisterReturn } from 'react-hook-form';
import { Campo } from '@/components/form/Campo';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import {
  parcelaDaAtual,
  type CamposDaParcelada as Campos,
  type FaturaAtual,
} from '@/features/cartao/lib/esquemasParcelada';
import { formatarMes } from '@/lib/mes';

const SIM_OU_NAO = [
  { valor: 'SIM', rotulo: 'Sim' },
  { valor: 'NAO', rotulo: 'Não' },
];

const PERGUNTAS = {
  NO_APP: 'já está no app?',
  NO_VALOR_INFORMADO: 'já está no valor que você informou?',
};

type Props = {
  registrar: (campo: keyof Campos) => UseFormRegisterReturn;
  erros: { [campo in keyof Campos]?: { message?: string } } | undefined;
  /** O que está digitado agora, para o número da parcela na pergunta. */
  valores: Pick<Campos, 'parcelas' | 'pagas'>;
  /** Null enquanto a tela não sabe qual é: aí não há pergunta. */
  atual: FaturaAtual | null;
};

/** O que a pessoa sabe de cabeça sobre a compra. O mesmo no cadastro do cartão e na tela avulsa. */
export function CamposDaParcelada({ registrar, erros, valores, atual }: Props) {
  const mes = atual && formatarMes(atual.mes);
  const numero = parcelaDaAtual(valores);
  return (
    <>
      <Campo
        rotulo="Descrição (opcional)"
        placeholder="Ex.: Geladeira"
        erro={erros?.descricao?.message}
        {...registrar('descricao')}
      />
      <Campo
        rotulo="Valor total da compra"
        inputMode="decimal"
        placeholder="0,00"
        dica="O valor inteiro, com juros se tiver."
        erro={erros?.valorTotal?.message}
        {...registrar('valorTotal')}
      />
      <Campo
        rotulo="Em quantas vezes"
        inputMode="numeric"
        placeholder="Ex.: 3"
        erro={erros?.parcelas?.message}
        {...registrar('parcelas')}
      />
      <Campo
        rotulo="Quantas você já pagou"
        inputMode="numeric"
        dica={mes ? `Conte só as de antes da fatura de ${mes}.` : undefined}
        erro={erros?.pagas?.message}
        // Começa em zero: selecionar tudo deixa digitar por cima
        onFocus={(evento) => evento.target.select()}
        {...registrar('pagas')}
      />
      {atual?.pergunta && (
        <GrupoOpcoes
          legenda={`A ${numero === null ? '' : `${numero}ª `}parcela, da fatura de ${mes}, ${PERGUNTAS[atual.pergunta]}`}
          opcoes={SIM_OU_NAO}
          dica={
            atual.pergunta === 'NO_APP'
              ? 'Também é Sim se você somou essa parcela no valor inicial da fatura.'
              : undefined
          }
          registro={registrar('incluida')}
        />
      )}
    </>
  );
}
