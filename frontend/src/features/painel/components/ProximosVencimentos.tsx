import { useState } from 'react';
import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import { DialogoConfirmarNoCartao } from '@/components/dialogos/DialogoConfirmarNoCartao';
import { DialogoPagarFatura } from '@/components/dialogos/DialogoPagarFatura';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { Vencimento } from '@/features/painel/api/painel';
import { useVencimentos } from '@/features/painel/hooks/usePainel';
import {
  chaveDoVencimento,
  dataSugerida,
  linkDaFatura,
  ondeCai,
  previstoDoVencimento,
  textoDoBotao,
} from '@/features/painel/lib/vencimentos';
import { mensagemErro } from '@/lib/errosApi';
import { dicaConfirmar } from '@/lib/confirmarPrevisto';
import { LINK_PRIMARIO } from '@/lib/estilos';
import { motivoDaDataMovida } from '@/lib/dataMovida';
import { formatarData } from '@/lib/formatadores';
import { tomDoTipo } from '@/lib/tomDoValor';

/**
 * O que vence até daqui a 30 dias, com os atrasados no topo, na ordem da API. Sempre de hoje: não segue o mês do topo.
 * Confirmar e pagar usam os mesmos diálogos de Recorrências e Cartões, que recarregam o painel ao terminar.
 */
export function ProximosVencimentos() {
  const vencimentos = useVencimentos();
  const [aberto, setAberto] = useState<Vencimento | null>(null);

  return (
    <section aria-labelledby="titulo-vencimentos" className="space-y-3">
      <div>
        <h2 id="titulo-vencimentos" className="text-lg font-semibold">
          Próximos vencimentos
        </h2>
        <p className="text-sm text-texto-suave">
          Atrasados e os próximos 30 dias, a contar de hoje
        </p>
      </div>
      {vencimentos.isPending ? (
        <Carregando texto="Carregando vencimentos…" />
      ) : vencimentos.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os vencimentos: ${mensagemErro(vencimentos.error)}`}
          aoTentarDeNovo={() => vencimentos.refetch()}
        />
      ) : vencimentos.data.length === 0 ? (
        <Vazio>Nada para pagar ou receber nos próximos 30 dias.</Vazio>
      ) : (
        <div className="rounded-2xl border border-borda bg-superficie">
          {/* Só no desktop: no celular, cada linha vira um bloco com os próprios rótulos */}
          <div
            aria-hidden="true"
            className="hidden grid-cols-[11rem_1fr_10rem_8rem_9rem] gap-3 border-b border-l-4 border-borda border-l-transparent px-4 py-2 text-xs font-semibold text-texto-suave uppercase md:grid"
          >
            <span>Data</span>
            <span>Nome</span>
            <span>Conta ou cartão</span>
            <span className="text-right">Valor</span>
            <span />
          </div>
          <ul aria-label="Próximos vencimentos" className="divide-y divide-borda">
            {vencimentos.data.map((vencimento) => (
              <Linha
                key={chaveDoVencimento(vencimento)}
                vencimento={vencimento}
                aoAgir={() => setAberto(vencimento)}
              />
            ))}
          </ul>
        </div>
      )}
      {aberto && (
        <Dialogo
          key={chaveDoVencimento(aberto)}
          vencimento={aberto}
          aoFechar={() => setAberto(null)}
        />
      )}
    </section>
  );
}

function Linha({ vencimento, aoAgir }: { vencimento: Vencimento; aoAgir: () => void }) {
  const texto = textoDoBotao(vencimento);
  const dica =
    vencimento.acao === 'CONFIRMAR'
      ? dicaConfirmar({ tipo: vencimento.movimento, cartao: vencimento.cartao })
      : undefined;
  const link = linkDaFatura(vencimento);
  // Recorrência no cartão não se paga: atrasada, só espera a confirmação. A fatura atrasada continua vermelha.
  const noCartao = vencimento.acao === 'CONFIRMAR' && vencimento.cartao !== null;
  const destaque = !vencimento.atrasado
    ? 'border-l-transparent'
    : noCartao
      ? 'border-l-alerta bg-alerta-fundo/40'
      : 'border-l-erro bg-erro-fundo/40';
  return (
    <li
      className={`grid grid-cols-[1fr_auto] border-l-4 gap-x-3 gap-y-1 px-4 py-3 md:grid-cols-[11rem_1fr_10rem_8rem_9rem] md:items-center ${destaque}`}
    >
      <span className="col-span-2 flex flex-wrap items-center gap-2 text-sm text-texto-suave md:col-span-1 md:text-texto">
        {formatarData(vencimento.data)}
        {vencimento.dataDaRegra && (
          <span className="text-xs text-texto-suave">
            ({motivoDaDataMovida(vencimento.dataDaRegra)})
          </span>
        )}
        {/* O destaque não é só a cor: a palavra vai junto */}
        {vencimento.atrasado &&
          (noCartao ? (
            <span className="rounded-full bg-alerta-fundo px-2 py-0.5 text-xs font-semibold text-alerta">
              Aguardando confirmação
            </span>
          ) : (
            <span className="rounded-full bg-erro-fundo px-2 py-0.5 text-xs font-semibold text-erro">
              Atrasado
            </span>
          ))}
      </span>
      <span className="col-start-1 row-start-2 min-w-0 font-medium break-words md:col-start-auto md:row-start-auto">
        {link ? <LinkTexto to={link}>{vencimento.nome}</LinkTexto> : vencimento.nome}
      </span>
      <span className="col-start-1 row-start-3 min-w-0 text-sm break-words text-texto-suave md:col-start-auto md:row-start-auto">
        {ondeCai(vencimento)}
      </span>
      <Valor
        valor={vencimento.valor}
        tom={vencimento.tipo === 'FATURA' ? 'despesa' : tomDoTipo(vencimento.movimento)}
        comSinal
        className="col-start-2 row-start-2 text-right font-semibold md:col-start-auto md:row-start-auto"
      />
      <span className="col-span-2 md:col-span-1 md:text-right">
        {texto && (
          <button
            type="button"
            className={`${LINK_PRIMARIO} mt-2 md:mt-0`}
            title={dica}
            aria-description={dica}
            onClick={aoAgir}
          >
            {texto}
          </button>
        )}
      </span>
    </li>
  );
}

function Dialogo({ vencimento, aoFechar }: { vencimento: Vencimento; aoFechar: () => void }) {
  if (vencimento.acao === 'PAGAR' && vencimento.cartao) {
    return (
      <DialogoPagarFatura
        cartao={{ ...vencimento.cartao, conta: vencimento.conta }}
        fatura={{
          mesReferencia: vencimento.mesReferencia,
          vencimento: vencimento.data,
          total: vencimento.valor,
        }}
        aoFechar={aoFechar}
      />
    );
  }
  if (vencimento.acao !== 'CONFIRMAR' || !vencimento.recorrenciaId) return null;
  const previsto = previstoDoVencimento({ ...vencimento, recorrenciaId: vencimento.recorrenciaId });
  const DialogoDeConfirmar = previsto.cartao ? DialogoConfirmarNoCartao : DialogoConfirmar;
  return (
    <DialogoDeConfirmar
      previsto={previsto}
      dataSugerida={dataSugerida(vencimento)}
      aoConcluir={aoFechar}
      aoCancelar={aoFechar}
    />
  );
}
