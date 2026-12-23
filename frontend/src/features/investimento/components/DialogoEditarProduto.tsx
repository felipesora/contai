import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { z } from 'zod';
import { Campo } from '@/components/form/Campo';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Investimento } from '@/api/investimentos';
import { CampoTipo } from '@/features/investimento/components/CampoTipo';
import { useEditarInvestimento } from '@/features/investimento/hooks/useInvestimentos';
import { esquemaEditarInvestimento } from '@/features/investimento/lib/esquemasInvestimento';
import { useAviso } from '@/hooks/useAviso';
import { ehNegativo, lerValorDigitado, valorParaDigitar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

export function DialogoEditarProduto({
  produto,
  aoFechar,
}: {
  produto: Investimento;
  aoFechar: () => void;
}) {
  const avisar = useAviso();
  const editar = useEditarInvestimento(produto.id);
  // Só existe em dado antigo, e o campo não aceita negativo: vai de volta como está
  const inicialNegativo = ehNegativo(produto.aplicadoInicial);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<z.infer<typeof esquemaEditarInvestimento>>({
    resolver: zodResolver(esquemaEditarInvestimento),
    defaultValues: {
      nome: produto.nome,
      tipo: produto.tipo,
      instituicao: produto.instituicao ?? '',
      aplicadoInicial: valorParaDigitar(produto.aplicadoInicial),
    },
  });

  const enviar = handleSubmit((form) =>
    editar.mutate(
      {
        nome: form.nome,
        tipo: form.tipo,
        instituicao: form.instituicao || null,
        aplicadoInicial: inicialNegativo
          ? produto.aplicadoInicial
          : lerValorDigitado(form.aplicadoInicial)!,
      },
      {
        onSuccess: () => {
          avisar('Produto alterado.');
          aoFechar();
        },
      },
    ),
  );

  return (
    <DialogoConfirmacao
      titulo="Editar produto"
      textoConfirmar="Salvar"
      confirmando={editar.isPending}
      erro={editar.isError ? mensagemErro(editar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoFechar}
    >
      <form
        noValidate
        className="flex flex-col gap-4 text-texto"
        onSubmit={enviar}
        onChange={limparErro(editar)}
      >
        <Campo rotulo="Nome do produto" erro={errors.nome?.message} {...register('nome')} />
        <CampoTipo erro={errors.tipo?.message} {...register('tipo')} />
        <Campo
          rotulo="Instituição (opcional)"
          erro={errors.instituicao?.message}
          {...register('instituicao')}
        />
        {!inicialNegativo && (
          <Campo
            rotulo="Já estava aplicado no cadastro"
            inputMode="decimal"
            dica="Não inclui as aplicações que você registrou no ContAI."
            erro={errors.aplicadoInicial?.message}
            {...register('aplicadoInicial')}
          />
        )}
      </form>
    </DialogoConfirmacao>
  );
}
