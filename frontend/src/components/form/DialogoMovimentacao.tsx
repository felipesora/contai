import { useEffect, type ReactNode } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import type { Conta } from '@/api/contas';
import type { DadosMovimentacao } from '@/api/movimentacoes';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { DadoFixo } from '@/components/form/DadoFixo';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Nota } from '@/components/ui/Nota';
import { useContas } from '@/hooks/useContas';
import { avisoDeSaldo } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, valorParaDigitar, type ValorApi } from '@/lib/dinheiro';
import { dataAteHoje, descricao, valorPositivo } from '@/lib/esquemasDeCampo';
import { opcoesDeConta } from '@/lib/opcoesDeConta';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  perguntaDaTransferencia,
  posicaoNaReferencia,
} from '@/lib/referenciaDaConta';

const esquema = z.object({
  contaId: z.string().min(1, { error: 'Escolha a conta.' }),
  valor: valorPositivo,
  data: dataAteHoje,
  descricao,
  jaEstavaNoSaldo: z.enum(['sim', 'nao']),
});

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

export type DadosDaPrevia = {
  valor: ValorApi;
  data: string;
  /** Undefined enquanto a pessoa não escolhe. */
  conta: Conta | undefined;
  /** Falso quando o dinheiro já está contado no saldo que a pessoa informou (ADR 0022). */
  mudaOSaldo: boolean;
};

type Props = {
  titulo: string;
  textoConfirmar: string;
  /** Se o dinheiro sai da conta comum (aplicação) ou entra nela (resgate). */
  ponta: 'origem' | 'destino';
  rotuloConta: string;
  rotuloValor: string;
  /** Na edição: a conta não muda, e o resto vem preenchido. A descrição só se muda aqui: ao criar, não é pedida. */
  gravada?: {
    conta: { id: string; nome: string } | null;
    valor: ValorApi;
    data: string;
    descricao: string | null;
    /** A resposta de "já estava no saldo?" da conta. Nula se não envolve uma conta comum. */
    incluidoNoSaldoDaConta: boolean | null;
  };
  /** Entre o valor e a data. */
  opcaoExtra?: ReactNode;
  /** O que vai acontecer com o que está digitado. Some enquanto salva: a lista recarrega antes de o diálogo fechar. */
  previa?: (dados: DadosDaPrevia) => ReactNode;
  children?: ReactNode;
  confirmando: boolean;
  erro?: string;
  /** A cada mudança no formulário, para a recusa anterior sair da tela. */
  aoMudar: () => void;
  aoConfirmar: (dados: DadosMovimentacao) => void;
  aoCancelar: () => void;
};

/**
 * O formulário de uma aplicação ou de um resgate, com os avisos da conta comum. Quem decide se a movimentação cabe no
 * produto é a API: a recusa aparece aqui dentro, sem fechar.
 */
export function DialogoMovimentacao({
  titulo,
  textoConfirmar,
  ponta,
  rotuloConta,
  rotuloValor,
  gravada,
  opcaoExtra,
  previa,
  children,
  confirmando,
  erro,
  aoMudar,
  aoConfirmar,
  aoCancelar,
}: Props) {
  const consulta = useContas();
  const contas = consulta.data ?? [];
  /** A gravada só vale na data dela. */
  const respostaInicial = (data: string) =>
    gravada?.incluidoNoSaldoDaConta && data === gravada.data ? 'sim' : 'nao';
  const {
    register,
    handleSubmit,
    control,
    getValues,
    setValue,
    formState: { errors },
  } = useForm<z.infer<typeof esquema>>({
    // Numa transferência antiga a outra conta pode faltar, e ela não é enviada na edição
    resolver: zodResolver(gravada ? esquema.extend({ contaId: z.string() }) : esquema),
    defaultValues: {
      contaId: gravada?.conta?.id ?? '',
      valor: gravada ? valorParaDigitar(gravada.valor) : '',
      data: gravada?.data ?? hojeIso(),
      descricao: gravada?.descricao ?? '',
      jaEstavaNoSaldo: gravada ? respostaInicial(gravada.data) : 'nao',
    },
  });

  // A lista pode chegar depois de o diálogo abrir
  const contaUnica = !gravada && contas.length === 1 ? contas[0].id : null;
  useEffect(() => {
    if (contaUnica && !getValues('contaId')) setValue('contaId', contaUnica);
  }, [contaUnica, getValues, setValue]);

  const [contaId, valorDigitado, data, jaEstavaNoSaldo] = useWatch({
    control,
    name: ['contaId', 'valor', 'data', 'jaEstavaNoSaldo'],
  });
  const conta = contas.find((c) => c.id === contaId);
  const valor = lerValorDigitado(valorDigitado);
  const posicao = conta && data ? posicaoNaReferencia(data, conta.dataReferencia) : null;
  const perguntar = posicao === 'mesmoDia';
  const jaEstava = perguntar && jaEstavaNoSaldo === 'sim';

  const avisoSaldo =
    ponta === 'origem' && conta
      ? avisoDeSaldo(
          conta,
          { valor, data, jaEstavaNoSaldo: jaEstava },
          gravada && {
            valor: gravada.valor,
            data: gravada.data,
            jaEstavaNoSaldo: gravada.incluidoNoSaldoDaConta === true,
          },
        )
      : null;
  const textoDaPrevia =
    valor && valor !== '0.00' && data
      ? previa?.({ valor, data, conta, mudaOSaldo: posicao !== 'antes' && !jaEstava })
      : null;

  // A resposta vale para uma conta e uma data. De volta à data gravada, volta a gravada
  const refazerPergunta = () => setValue('jaEstavaNoSaldo', respostaInicial(getValues('data')));

  /**
   * Sem mudança na edição, não vai nada, e a API mantém a gravada: a linha pode vir do cache, de antes de uma correção
   * do saldo, e reenviá-la desfaria a inclusão que a correção fez.
   */
  const respostaParaEnviar = (resposta: 'sim' | 'nao', data: string) =>
    gravada && data === gravada.data && resposta === respostaInicial(data)
      ? undefined
      : resposta === 'sim';

  const enviar = handleSubmit((form) =>
    aoConfirmar({
      contaId: form.contaId,
      valor: lerValorDigitado(form.valor)!,
      data: form.data,
      descricao: gravada ? form.descricao || null : undefined,
      incluidoNoSaldoDaConta: perguntar
        ? respostaParaEnviar(form.jaEstavaNoSaldo, form.data)
        : undefined,
    }),
  );

  return (
    <DialogoConfirmacao
      titulo={titulo}
      textoConfirmar={textoConfirmar}
      confirmando={confirmando}
      erro={erro}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form
        noValidate
        className="flex flex-col gap-4 text-texto"
        onSubmit={enviar}
        onChange={aoMudar}
      >
        {children && <div className="text-sm text-texto-suave">{children}</div>}

        {gravada?.conta && <DadoFixo rotulo={rotuloConta}>{gravada.conta.nome}</DadoFixo>}
        {!gravada &&
          (consulta.isSuccess && contas.length === 0 ? (
            <div className="space-y-1 text-sm">
              <p className={errors.contaId ? 'text-erro' : 'text-texto-suave'}>
                Você precisa de uma conta corrente, poupança ou dinheiro.
              </p>
              <LinkTexto to="/contas/nova">Criar conta comum</LinkTexto>
            </div>
          ) : (
            <CampoSelecao
              rotulo={rotuloConta}
              opcoes={
                consulta.isPending
                  ? [{ valor: '', rotulo: 'Carregando contas…' }]
                  : opcoesDeConta(contas, null)
              }
              dica={consulta.isError ? 'Não foi possível carregar as contas.' : undefined}
              erro={errors.contaId?.message}
              {...register('contaId', { onChange: refazerPergunta })}
            />
          ))}

        <Campo
          rotulo={rotuloValor}
          inputMode="decimal"
          placeholder="0,00"
          erro={errors.valor?.message}
          {...register('valor')}
        />
        {opcaoExtra}
        <Campo
          rotulo="Data"
          type="date"
          max={hojeIso()}
          erro={errors.data?.message}
          {...register('data', { onChange: refazerPergunta })}
        />

        {posicao === 'antes' && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
        {conta && perguntar && (
          <GrupoOpcoes
            legenda={perguntaDaTransferencia(conta, ponta)}
            opcoes={OPCOES_SIM_NAO}
            registro={register('jaEstavaNoSaldo')}
          />
        )}
        {!confirmando && avisoSaldo && <AvisoReferencia>{avisoSaldo}</AvisoReferencia>}
        {!confirmando && !avisoSaldo && textoDaPrevia && <Nota>{textoDaPrevia}</Nota>}
        {gravada && (
          <Campo
            rotulo="Descrição (opcional)"
            erro={errors.descricao?.message}
            {...register('descricao')}
          />
        )}
      </form>
    </DialogoConfirmacao>
  );
}
