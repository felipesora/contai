import { useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import type {
  DadosEditarRecorrencia,
  DadosNovaRecorrencia,
  Recorrencia,
} from '@/features/recorrencia/api/recorrencias';
import { ComRecorrencia } from '@/features/recorrencia/components/ComRecorrencia';
import { FormularioRecorrencia } from '@/features/recorrencia/components/FormularioRecorrencia';
import { useEditarRecorrencia } from '@/features/recorrencia/hooks/useRecorrencias';
import { useAviso } from '@/hooks/useAviso';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function EditarRecorrencia() {
  const { recorrenciaId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComRecorrencia recorrenciaId={recorrenciaId}>
        {(recorrencia, contas) => <Editar recorrencia={recorrencia} contas={contas} />}
      </ComRecorrencia>
    </section>
  );
}

function Editar({ recorrencia, contas }: { recorrencia: Recorrencia; contas: Conta[] }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const editar = useEditarRecorrencia(recorrencia.id);

  return (
    <>
      <CabecalhoTela
        titulo="Editar recorrência"
        subtitulo={recorrencia.nome}
        voltarPara="/recorrencias"
      />
      <FormularioRecorrencia
        contas={contas}
        recorrencia={recorrencia}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar recorrência"
        aoEnviar={(dados, aoErro) =>
          editar.mutate(soOQueMuda(dados), {
            onSuccess: () => {
              avisar(`Recorrência ${dados.nome} alterada.`);
              navigate('/recorrencias');
            },
            onError: aoErro,
          })
        }
      />
    </>
  );
}

/** Tipo, frequência, mês do ano e início não mudam, e ficam de fora. */
function soOQueMuda(dados: DadosNovaRecorrencia): DadosEditarRecorrencia {
  const { nome, valor, categoriaId, regra } = dados;
  const destino = 'cartaoId' in dados ? { cartaoId: dados.cartaoId } : { contaId: dados.contaId };
  return { nome, valor, categoriaId, regra, ...destino };
}
