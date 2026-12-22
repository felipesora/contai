import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { TIPOS_CATEGORIA } from '@/api/categorias';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { useCriarCategoria } from '@/features/categoria/hooks/useCategoriasEscrita';
import {
  ROTULOS_TIPO_CATEGORIA,
  esquemaNovaCategoria,
  type FormNovaCategoria,
} from '@/features/categoria/lib/esquemasCategoria';
import { useAviso } from '@/hooks/useAviso';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

const CAMPOS_DO_BACKEND = ['nome', 'tipo'] as const;

const OPCOES_TIPO = TIPOS_CATEGORIA.map((tipo) => ({
  valor: tipo,
  rotulo: ROTULOS_TIPO_CATEGORIA[tipo],
}));

export function NovaCategoria() {
  const navigate = useNavigate();
  const avisar = useAviso();
  const criar = useCriarCategoria();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormNovaCategoria>({
    resolver: zodResolver(esquemaNovaCategoria),
    defaultValues: { nome: '', tipo: 'DESPESA' },
  });

  const enviar = handleSubmit((form) =>
    criar.mutate(
      { nome: form.nome, tipo: form.tipo },
      {
        onSuccess: () => {
          avisar(`Categoria ${form.nome} criada.`);
          navigate('/categorias');
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  // Nome repetido vem sem campo (só a mensagem): aparece aqui, acima do formulário.
  const mostrarErroGeral =
    criar.isError && errosDeCampo(criar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela titulo="Nova categoria" voltarPara="/categorias" />

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(criar.error)}</Alerta>}

        <Campo
          rotulo="Nome da categoria"
          placeholder="Ex.: Mercado"
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <CampoSelecao
          rotulo="Tipo"
          opcoes={OPCOES_TIPO}
          dica="O tipo não muda depois de criado."
          erro={errors.tipo?.message}
          {...register('tipo')}
        />

        <BotaoEnviar enviando={criar.isPending} textoEnviando="Criando…">
          Criar categoria
        </BotaoEnviar>
      </form>
    </section>
  );
}
