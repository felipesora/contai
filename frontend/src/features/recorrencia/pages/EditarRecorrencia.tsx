import { useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { ComRecorrencia } from '@/features/recorrencia/components/ComRecorrencia';
import { FormularioRecorrencia } from '@/features/recorrencia/components/FormularioRecorrencia';
import { useEditarRecorrencia } from '@/features/recorrencia/hooks/useRecorrencias';

export function EditarRecorrencia() {
  const { recorrenciaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComRecorrencia recorrenciaId={recorrenciaId}>
        {(recorrencia, contas) => <Editar recorrencia={recorrencia} contas={contas} />}
      </ComRecorrencia>
    </section>
  );
}

function Editar({ recorrencia, contas }: { recorrencia: Recorrencia; contas: Conta[] }) {
  const navigate = useNavigate();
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
        // Só o que muda vai para a API: tipo, frequência, mês do ano e início ficam de fora
        aoEnviar={({ nome, valor, contaId, categoriaId, regra }, aoErro) =>
          editar.mutate(
            { nome, valor, contaId, categoriaId, regra },
            { onSuccess: () => navigate('/recorrencias'), onError: aoErro },
          )
        }
      />
    </>
  );
}
