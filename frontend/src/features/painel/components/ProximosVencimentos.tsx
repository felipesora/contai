import { useState } from 'react';
import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import { DialogoConfirmarNoCartao } from '@/components/dialogos/DialogoConfirmarNoCartao';
import { DialogoPagarFatura } from '@/components/dialogos/DialogoPagarFatura';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Selo } from '@/components/ui/Selo';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { Vencimento } from '@/features/painel/api/painel';
import { Bloco } from '@/features/painel/components/Bloco';
import { AreaCarregando, EsqueletoDeLinhas } from '@/features/painel/components/Esqueletos';
import { IconeVencimento } from '@/features/painel/components/IconeVencimento';
import { useVencimentos } from '@/features/painel/hooks/usePainel';
import {
  chaveDoVencimento,
  dataSugerida,
  linkDaFatura,
  ondeCai,
  previstoDoVencimento,
  textoDoAviso,
  textoDoBotao,
} from '@/features/painel/lib/vencimentos';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { dicaConfirmar } from '@/lib/confirmarPrevisto';
import { LINK_SECUNDARIO } from '@/lib/estilos';
import { motivoDaDataMovida } from '@/lib/dataMovida';
import { formatarData } from '@/lib/formatadores';

/**
 * O que vence até daqui a 30 dias, com os atrasados no topo, na ordem da API. Sempre de hoje: não segue o mês do topo.
 * Confirmar e pagar usam os mesmos diálogos de Recorrências e Cartões, que recarregam o painel ao terminar.
 */
export function ProximosVencimentos() {
  const vencimentos = useVencimentos();
  const [aberto, setAberto] = useState<Vencimento | null>(null);

  return (
    <Bloco
      id="titulo-vencimentos"
      titulo="Próximos vencimentos"
      nota="Atrasados e os próximos 30 dias, a contar de hoje"
    >
      {vencimentos.isPending ? (
        <AreaCarregando texto="Carregando vencimentos…">
          <EsqueletoDeLinhas />
        </AreaCarregando>
      ) : vencimentos.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os vencimentos: ${mensagemErro(vencimentos.error)}`}
          aoTentarDeNovo={() => vencimentos.refetch()}
        />
      ) : vencimentos.data.length === 0 ? (
        <Vazio>Nada para pagar ou receber nos próximos 30 dias.</Vazio>
      ) : (
        // A margem negativa desconta o espaço lateral da LinhaDeLista, que já vem com o dela
        <ul aria-label="Próximos vencimentos" className="-mx-4 divide-y divide-borda">
          {vencimentos.data.map((vencimento) => (
            <Linha
              key={chaveDoVencimento(vencimento)}
              vencimento={vencimento}
              aoAgir={() => setAberto(vencimento)}
            />
          ))}
        </ul>
      )}
      {aberto && (
        <Dialogo
          key={chaveDoVencimento(aberto)}
          vencimento={aberto}
          aoFechar={() => setAberto(null)}
        />
      )}
    </Bloco>
  );
}

function Linha({ vencimento, aoAgir }: { vencimento: Vencimento; aoAgir: () => void }) {
  const texto = textoDoBotao(vencimento);
  const dica =
    vencimento.acao === 'CONFIRMAR'
      ? dicaConfirmar({ tipo: vencimento.movimento, cartao: vencimento.cartao })
      : undefined;
  const link = linkDaFatura(vencimento);
  return (
    <LinhaDeLista
      icone={<IconeVencimento vencimento={vencimento} />}
      titulo={
        link ? (
          // O ::after aumenta a área de toque para 44px sem aumentar a linha
          <LinkTexto
            to={link}
            className="relative inline-block after:absolute after:inset-x-0 after:-inset-y-2.5"
          >
            {vencimento.nome}
          </LinkTexto>
        ) : (
          vencimento.nome
        )
      }
      detalhe={<Detalhe vencimento={vencimento} />}
      valor={
        <Valor
          valor={vencimento.valor}
          // Aqui o vermelho é só do atraso: na despesa, ele esconderia o que está atrasado
          tom={vencimento.movimento === 'RECEITA' ? 'receita' : 'neutro'}
          comSinal
        />
      }
      acoes={
        texto && (
          <button
            type="button"
            className={`${LINK_SECUNDARIO} mr-2`}
            title={dica}
            aria-description={dica}
            onClick={aoAgir}
          >
            {texto}
          </button>
        )
      }
    />
  );
}

function Detalhe({ vencimento }: { vencimento: Vencimento }) {
  // Recorrência no cartão não se paga: atrasada, só espera a confirmação. A fatura atrasada continua vermelha.
  const noCartao = vencimento.acao === 'CONFIRMAR' && vencimento.cartao !== null;
  const onde = ondeCai(vencimento);
  return (
    <span className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
      {vencimento.atrasado &&
        (noCartao ? (
          <Selo tom="alerta">Aguardando confirmação</Selo>
        ) : (
          <Selo tom="erro">Atrasado</Selo>
        ))}
      <span>{formatarData(vencimento.data)}</span>
      {vencimento.dataDaRegra && (
        <span className="text-xs">({motivoDaDataMovida(vencimento.dataDaRegra)})</span>
      )}
      {onde && <span className="min-w-0 break-words">{onde}</span>}
    </span>
  );
}

function Dialogo({ vencimento, aoFechar }: { vencimento: Vencimento; aoFechar: () => void }) {
  const avisar = useAviso();
  const aoConcluir = () => {
    aoFechar();
    avisar(textoDoAviso(vencimento));
  };
  if (vencimento.acao === 'PAGAR' && vencimento.cartao) {
    return (
      <DialogoPagarFatura
        cartao={{ ...vencimento.cartao, conta: vencimento.conta }}
        fatura={{
          mesReferencia: vencimento.mesReferencia,
          vencimento: vencimento.data,
          total: vencimento.valor,
        }}
        aoConcluir={aoConcluir}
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
      aoConcluir={aoConcluir}
      aoCancelar={aoFechar}
    />
  );
}
