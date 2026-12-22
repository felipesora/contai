import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { DadoFixo } from '@/components/form/DadoFixo';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { useEditarConta } from '@/features/conta/hooks/useContasEscrita';
import { esquemaEditarConta, type FormEditarConta } from '@/features/conta/lib/esquemasConta';
import { ROTULOS_TIPO_CONTA } from '@/features/conta/lib/regrasConta';
import { useAviso } from '@/hooks/useAviso';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

const CAMPOS_DO_BACKEND = ['nome', 'instituicao', 'produto'] as const;

const opcional = (texto: string) => (texto.trim() ? texto.trim() : null);

export function EditarConta() {
  const { contaId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComConta contaId={contaId}>{(conta) => <Formulario conta={conta} />}</ComConta>
    </section>
  );
}

function Formulario({ conta }: { conta: Conta }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const editar = useEditarConta(conta.id);
  const ehInvestimento = conta.tipo === 'INVESTIMENTO';
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormEditarConta>({
    resolver: zodResolver(esquemaEditarConta),
    defaultValues: {
      nome: conta.nome,
      tipo: conta.tipo,
      instituicao: conta.instituicao ?? '',
      produto: conta.produto ?? '',
    },
  });

  const enviar = handleSubmit((form) =>
    editar.mutate(
      {
        nome: form.nome.trim(),
        instituicao: opcional(form.instituicao),
        produto: ehInvestimento ? opcional(form.produto) : null,
      },
      {
        onSuccess: () => {
          avisar(`Conta ${form.nome.trim()} alterada.`);
          navigate(`/contas/${conta.id}`);
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  const mostrarErroGeral =
    editar.isError && errosDeCampo(editar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <>
      <CabecalhoTela
        titulo="Editar conta"
        subtitulo={conta.nome}
        voltarPara={`/contas/${conta.id}`}
      />

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(editar.error)}</Alerta>}

        <Campo
          rotulo="Nome da conta"
          placeholder="Ex.: Nubank"
          erro={errors.nome?.message}
          {...register('nome')}
        />
        {/* Só leitura: com lançamentos, trocar o tipo mudaria o painel do passado. */}
        <DadoFixo rotulo="Tipo" dica="O tipo da conta não muda.">
          {ROTULOS_TIPO_CONTA[conta.tipo]}
        </DadoFixo>
        {ehInvestimento && (
          <Campo
            rotulo="Produto"
            placeholder="Ex.: CDB, Tesouro Selic, ações"
            erro={errors.produto?.message}
            {...register('produto')}
          />
        )}
        <Campo
          rotulo="Instituição (opcional)"
          placeholder="Ex.: Nubank, Itaú"
          erro={errors.instituicao?.message}
          {...register('instituicao')}
        />
        <p className="text-sm text-texto-suave">
          O saldo é corrigido em “Corrigir saldo de hoje”, na tela da conta.
        </p>

        <BotaoEnviar enviando={editar.isPending} textoEnviando="Salvando…">
          Salvar alterações
        </BotaoEnviar>
      </form>
    </>
  );
}
