import { useEffect } from 'react';
import type { Vencimento } from '@/features/painel/api/painel';
import { CardDaCarteira } from '@/features/painel/components/CardDaCarteira';
import { DialogoDoVencimento } from '@/features/painel/components/DialogoDoVencimento';
import { EsqueletoDaCarteira } from '@/features/painel/components/Esqueletos';
import type { EstadoDaCarteira } from '@/features/painel/hooks/useCarteira';
import { useSaldos, useVencimentos } from '@/features/painel/hooks/usePainel';
import { conteudoDaCarteira } from '@/features/painel/lib/carteira';
import { chaveDoVencimento, textoDoBotao } from '@/features/painel/lib/vencimentos';
import type { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useMes } from '@/hooks/useMes';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { mesDaData } from '@/lib/datas';

type Props = {
  nome: string;
  carteira: EstadoDaCarteira;
  pagamento: Pick<
    ReturnType<typeof useDialogoDaLista<Vencimento>>,
    'dialogo' | 'abrir' | 'fechar' | 'concluir'
  >;
  /** O X some junto com o card: o foco precisa ir para outro lugar. */
  aoFechar: () => void;
};

/**
 * Liga a carteira aos dados do painel. Em outro mês não desenha nada, mas continua montada: montar de novo na volta
 * buscaria os vencimentos outra vez.
 */
export function CarteiraDoPainel({ nome, carteira, pagamento, aoFechar }: Props) {
  const { dialogo } = pagamento;
  return (
    <>
      <Card nome={nome} carteira={carteira} aoAgir={pagamento.abrir} aoFechar={aoFechar} />
      {/* Fora do card: uma recarga pode mudar o que ele mostra, e o diálogo aberto não pode sumir com isso */}
      {dialogo && (
        <DialogoDoVencimento
          key={chaveDoVencimento(dialogo)}
          vencimento={dialogo}
          aoConcluir={() => {
            carteira.pagouPelaCarteira(dialogo);
            pagamento.concluir();
          }}
          aoFechar={pagamento.fechar}
        />
      )}
    </>
  );
}

type PropsCard = Pick<Props, 'nome' | 'carteira' | 'aoFechar'> & {
  aoAgir: (vencimento: Vencimento) => void;
};

function Card({ nome, carteira, aoAgir, aoFechar }: PropsCard) {
  const { hoje, primeiraVez, recemPago, mostrouBoasVindas } = carteira;
  const { mes } = useMes();
  const vencimentos = useVencimentos();
  const saldos = useSaldos(mes);
  const valoresOcultos = useValoresOcultos();

  const noMesAtual = mes === mesDaData(hoje);
  const falhou = vencimentos.isError || saldos.isError;
  // Na troca de mês, o previsto na mão ainda é o de outro mês
  const carregando = vencimentos.isPending || saldos.isPending || saldos.isPlaceholderData;

  const conteudo =
    noMesAtual && !falhou && !carregando
      ? conteudoDaCarteira({
          vencimentos: vencimentos.data,
          previsto: saldos.data.previsto,
          hoje,
          nome,
          primeiraVez,
          recemPago,
          valoresOcultos,
        })
      : null;
  const visivel = conteudo !== null && carteira.visivel(conteudo.situacao);

  const deuBoasVindas = visivel && conteudo.situacao === 'BOAS_VINDAS';
  useEffect(() => {
    if (deuBoasVindas) mostrouBoasVindas();
  }, [deuBoasVindas, mostrouBoasVindas]);

  // O erro aparece nos blocos de baixo, com o "tentar de novo"
  if (!noMesAtual || falhou) return null;
  if (carregando) return carteira.fechadaHoje ? null : <EsqueletoDaCarteira />;
  if (!visivel) return null;

  const { situacao, aparencia, texto, vencimentoDoBotao } = conteudo;
  return (
    <CardDaCarteira
      aparencia={aparencia}
      texto={texto}
      textoDoBotao={vencimentoDoBotao && textoDoBotao(vencimentoDoBotao)}
      aoAgir={() => vencimentoDoBotao && aoAgir(vencimentoDoBotao)}
      aoFechar={() => {
        carteira.fechar(situacao);
        aoFechar();
      }}
    />
  );
}
