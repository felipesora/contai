import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import type { Categoria } from '@/api/categorias';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { DadoFixo } from '@/components/form/DadoFixo';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComCategoria } from '@/features/categoria/components/ComCategoria';
import { useRenomearCategoria } from '@/features/categoria/hooks/useCategoriasEscrita';
import {
  ROTULOS_TIPO_CATEGORIA,
  esquemaRenomearCategoria,
  type FormRenomearCategoria,
} from '@/features/categoria/lib/esquemasCategoria';
import { useAviso } from '@/hooks/useAviso';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

const CAMPOS_DO_BACKEND = ['nome'] as const;

export function EditarCategoria() {
  const { categoriaId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComCategoria categoriaId={categoriaId}>
        {(categoria) => <Formulario categoria={categoria} />}
      </ComCategoria>
    </section>
  );
}

function Formulario({ categoria }: { categoria: Categoria }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const renomear = useRenomearCategoria(categoria.id);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormRenomearCategoria>({
    resolver: zodResolver(esquemaRenomearCategoria),
    defaultValues: { nome: categoria.nome },
  });

  const enviar = handleSubmit((form) =>
    renomear.mutate(form.nome, {
      onSuccess: () => {
        avisar(`Categoria ${form.nome} alterada.`);
        navigate('/categorias');
      },
      onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
    }),
  );

  const mostrarErroGeral =
    renomear.isError && errosDeCampo(renomear.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <>
      <CabecalhoTela
        titulo="Editar categoria"
        subtitulo={categoria.nome}
        voltarPara="/categorias"
      />

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(renomear.error)}</Alerta>}

        <Campo
          rotulo="Nome da categoria"
          placeholder="Ex.: Mercado"
          dica="O novo nome aparece também nos lançamentos antigos desta categoria."
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <DadoFixo rotulo="Tipo" dica="O tipo da categoria não muda.">
          {ROTULOS_TIPO_CATEGORIA[categoria.tipo]}
        </DadoFixo>

        <BotaoEnviar enviando={renomear.isPending} textoEnviando="Salvando…">
          Salvar nome
        </BotaoEnviar>
      </form>
    </>
  );
}
