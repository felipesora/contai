import { useNavigate, useParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { FormularioParcelada } from '@/features/cartao/components/FormularioParcelada';
import { useCriarCompra } from '@/features/cartao/hooks/useFaturas';
import { avisoDaCompraNova } from '@/features/cartao/lib/textosFatura';
import { useAviso } from '@/hooks/useAviso';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function ParceladaEmAndamento() {
  const { cartaoId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComCartao cartaoId={cartaoId}>{(cartao) => <Criar cartao={cartao} />}</ComCartao>
    </section>
  );
}

function Criar({ cartao }: { cartao: Cartao }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const criar = useCriarCompra(cartao.id, (compra, dados) => {
    avisar(avisoDaCompraNova(dados, compra.primeiraFatura));
    navigate(`/cartoes/${cartao.id}?fatura=${compra.primeiraFatura}`);
  });

  return (
    <>
      <CabecalhoTela
        titulo="Compra parcelada em andamento"
        subtitulo={cartao.nome}
        voltarPara={`/cartoes/${cartao.id}/compras/nova`}
      />
      <FormularioParcelada
        cartao={cartao}
        enviando={criar.isPending}
        erro={criar.error}
        aoEnviar={(dados, aoErro) => criar.mutate(dados, { onError: aoErro })}
      />
    </>
  );
}
