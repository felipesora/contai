import { useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { CamposRegra } from '@/components/form/CamposRegra';
import { Alerta } from '@/components/ui/Alerta';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import { CartaoVisual } from '@/features/cartao/components/CartaoVisual';
import { FaturasDoCadastro } from '@/features/cartao/components/FaturasDoCadastro';
import { ParcelasEmAndamento } from '@/features/cartao/components/ParcelasEmAndamento';
import { useFaturasEmAberto } from '@/features/cartao/hooks/useFaturasEmAberto';
import {
  esquemaCartaoForm,
  faturaAtualDoCadastro,
  parametrosDasDatas,
  tipoDoOutro,
  valoresDoFormulario,
  type FormCartao,
} from '@/features/cartao/lib/esquemasCartao';
import { regraNoCartao } from '@/features/cartao/lib/textosCartao';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { opcoesDeConta } from '@/lib/opcoesDeConta';

const CAMPOS_DO_BACKEND = ['nome', 'contaId', 'limite'] as const;

const SEM_FATURAS: FaturaEmAberto[] = [];

type Props = {
  /** As contas ativas que podem pagar a fatura, sem as de investimento. */
  contas: Conta[];
  /** Na edição, o cartão como está: aí não há valores iniciais nem parcelas. */
  cartao?: Cartao;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  /** `faturas` são as que a tela mostrou, para os valores iniciais. */
  aoEnviar: (form: FormCartao, faturas: FaturaEmAberto[], aoErro: (erro: Error) => void) => void;
};

/** O mesmo formulário cria e edita. */
export function FormularioCartao({ contas, cartao, enviando, erro, textoBotao, aoEnviar }: Props) {
  const inicial = valoresDoFormulario(contas, cartao);
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormCartao>({
    // O esquema muda com as faturas mostradas; o React Hook Form relê esta função a cada render
    resolver: (valores, contexto, opcoes) =>
      zodResolver(esquemaCartaoForm(faturas))(valores, contexto, opcoes),
    defaultValues: inicial,
  });

  const [nome, tipoFechamento, numeroFechamento, tipoVencimento, numeroVencimento, iniciais] =
    useWatch({
      control,
      name: [
        'nome',
        'tipoFechamento',
        'numeroFechamento',
        'tipoVencimento',
        'numeroVencimento',
        'iniciais',
      ],
    });
  const parametros = parametrosDasDatas({
    tipoFechamento,
    numeroFechamento,
    tipoVencimento,
    numeroVencimento,
  });
  const faltaODia =
    (tipoFechamento !== 'ULTIMO_DIA' && numeroFechamento.trim() === '') ||
    (tipoVencimento !== 'ULTIMO_DIA' && numeroVencimento.trim() === '');
  const mudouAsDatas =
    cartao !== undefined &&
    parametros !== null &&
    JSON.stringify(parametros) !== JSON.stringify(parametrosDasDatas(inicial));
  // Também na edição: a prévia mostra as datas que o modo escolhido dá
  const datas = useFaturasEmAberto(parametros);
  const faturas = (!cartao && datas.data) || SEM_FATURAS;

  const [mudouJunto, setMudouJunto] = useState<'fechamento' | 'vencimento' | null>(null);

  /** Trocar entre dia do mês e dia útil muda os dois campos. Os números saem: o dia 10 não é o 10º dia útil. */
  const aoTrocarTipo = (
    escolhido: FormCartao['tipoFechamento'],
    campoDoOutro: 'tipoFechamento' | 'tipoVencimento',
    tipoAtualDoOutro: FormCartao['tipoFechamento'],
  ) => {
    const novo = tipoDoOutro(escolhido, tipoAtualDoOutro);
    if (!novo) {
      // O aviso é da última troca: sem limpar, o de uma anterior voltaria
      setMudouJunto(null);
      return;
    }
    setValue(campoDoOutro, novo);
    setValue('numeroFechamento', '');
    setValue('numeroVencimento', '');
    setMudouJunto(campoDoOutro === 'tipoFechamento' ? 'fechamento' : 'vencimento');
  };

  const enviar = handleSubmit((form) =>
    aoEnviar(form, faturas, (erroApi) => {
      aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND);
      // A fatura atual pode ter fechado com a tela aberta: sem buscar de novo, a API recusaria sempre
      if (form.parcelas.length > 0) void datas.refetch();
    }),
  );

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    // wrap-reverse: no celular o cartão sobe para cima do formulário, sem mudar a ordem do foco
    <div className="flex flex-wrap-reverse items-end justify-center gap-x-10 gap-y-7">
      <form
        noValidate
        className="flex min-w-0 flex-[999_1_27.5rem] flex-col gap-4.5"
        onSubmit={enviar}
      >
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

        <Campo
          rotulo="Nome do cartão"
          placeholder="Ex.: Nubank"
          dica="Com o nome do banco, o cartão ganha as cores dele."
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <CamposRegra
          legenda="Quando fecha"
          tipo={tipoFechamento}
          registroTipo={register('tipoFechamento', {
            onChange: (e) => aoTrocarTipo(e.target.value, 'tipoVencimento', tipoVencimento),
          })}
          registroNumero={register('numeroFechamento')}
          erro={errors.numeroFechamento?.message}
          rotuloDiaFixo="Dia em que fecha"
          rotuloDiaUtil="Dia útil em que fecha"
          numero={numeroFechamento}
        />
        <CamposRegra
          legenda="Quando vence"
          tipo={tipoVencimento}
          registroTipo={register('tipoVencimento', {
            onChange: (e) => aoTrocarTipo(e.target.value, 'tipoFechamento', tipoFechamento),
          })}
          registroNumero={register('numeroVencimento')}
          erro={errors.numeroVencimento?.message}
          rotuloDiaFixo="Dia em que vence"
          rotuloDiaUtil="Dia útil em que vence"
          numero={numeroVencimento}
        />
        {/* Sai quando os dias estão preenchidos de novo */}
        {mudouJunto && faltaODia && (
          <p role="status" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
            Fechamento e vencimento contam do mesmo jeito: os dois por dia do mês ou os dois por dia
            útil. O {mudouJunto} mudou junto. Preencha o que ficou vazio.
          </p>
        )}
        {mudouAsDatas && (
          <p role="note" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
            Com as datas novas, as compras ainda não pagas podem mudar de fatura.
          </p>
        )}
        <FaturasDoCadastro
          datas={datas}
          comValores={!cartao}
          registrar={(mes) => register(`iniciais.${mes}`, { value: '0,00' })}
          regras={{
            fechamento: { tipo: tipoFechamento, numero: numeroFechamento },
            vencimento: { tipo: tipoVencimento, numero: numeroVencimento },
          }}
          erroDo={(mes) => errors.iniciais?.[mes]?.message}
        />

        <CampoSelecao
          rotulo="Conta que paga a fatura"
          opcoes={opcoesDeConta(contas, cartao?.conta ?? null)}
          dica="O dinheiro só sai da conta quando você paga a fatura."
          erro={errors.contaId?.message}
          {...register('contaId')}
        />
        <Campo
          rotulo="Limite (opcional)"
          inputMode="decimal"
          placeholder="Ex.: 5.000,00"
          erro={errors.limite?.message}
          {...register('limite')}
        />
        {!cartao && (
          <ParcelasEmAndamento
            control={control}
            register={register}
            erros={errors.parcelas}
            atual={faturaAtualDoCadastro(faturas, iniciais)}
          />
        )}

        {/* Salvar antes de as faturas chegarem deixaria de fora os valores iniciais delas */}
        <BotaoEnviar
          enviando={enviando || datas.isLoading}
          textoEnviando={enviando ? 'Salvando…' : 'Buscando as datas…'}
        >
          {textoBotao}
        </BotaoEnviar>
      </form>
      <div className="max-w-100 min-w-0 flex-[1_1_22.5rem]">
        <CartaoVisual
          nome={nome}
          fecha={regraNoCartao(tipoFechamento, numeroFechamento.trim())}
          vence={regraNoCartao(tipoVencimento, numeroVencimento.trim())}
        />
      </div>
    </div>
  );
}
