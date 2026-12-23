import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { DialogoAplicar } from '@/components/dialogos/DialogoAplicar';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Nota } from '@/components/ui/Nota';
import { Vazio } from '@/components/ui/Vazio';
import type { InvestimentoDetalhado } from '@/features/investimento/api/investimentos';
import { DialogoEditarProduto } from '@/features/investimento/components/DialogoEditarProduto';
import { DialogoResgatar } from '@/features/investimento/components/DialogoResgatar';
import { DialogosDeSaida } from '@/features/investimento/components/DialogosDeSaida';
import { DialogoValor } from '@/features/investimento/components/DialogoValor';
import { HistoricoDoProduto } from '@/features/investimento/components/HistoricoDoProduto';
import { ResumoDoProduto } from '@/features/investimento/components/ResumoDoProduto';
import {
  useDesarquivarInvestimento,
  useInvestimento,
} from '@/features/investimento/hooks/useInvestimentos';
import { tipoEInstituicao } from '@/features/investimento/lib/textosInvestimento';
import { useAviso } from '@/hooks/useAviso';
import { paraCentavos } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';

export function DetalheDoInvestimento() {
  const { produtoId = '' } = useParams();
  // A navegação do router roda numa transição: enquanto a lista carrega, esta tela continua montada
  const [saindo, setSaindo] = useState(false);
  if (saindo) return <Carregando texto="Voltando para os investimentos…" />;
  return <ComProduto produtoId={produtoId} aoSair={() => setSaindo(true)} />;
}

function ComProduto({ produtoId, aoSair }: { produtoId: string; aoSair: () => void }) {
  const { data: produto, isPending, error, refetch } = useInvestimento(produtoId);

  if (isPending) return <Carregando texto="Carregando produto…" />;
  if (error instanceof ApiError && error.status === 404) {
    return (
      <Vazio>
        <p>Produto não encontrado. Ele pode ter sido excluído.</p>
        <LinkTexto to="/investimentos" className="mt-2 inline-block">
          Ver meus investimentos
        </LinkTexto>
      </Vazio>
    );
  }
  if (!produto) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar o produto: ${mensagemErro(error)}`}
        aoTentarDeNovo={() => refetch()}
      />
    );
  }
  return <Detalhe produto={produto} aoSair={aoSair} />;
}

type DialogoAberto = 'aplicar' | 'resgatar' | 'atualizar' | 'editar' | 'arquivar' | 'excluir';

function Detalhe({ produto, aoSair }: { produto: InvestimentoDetalhado; aoSair: () => void }) {
  const [dialogo, setDialogo] = useState<DialogoAberto | null>(null);
  const fechar = () => setDialogo(null);
  const { arquivado } = produto;
  const zerado = paraCentavos(produto.valorAtual) === 0n && paraCentavos(produto.aplicado) > 0n;
  const botao = (qual: DialogoAberto, texto: string, classe = LINK_SECUNDARIO) => (
    <button type="button" className={classe} onClick={() => setDialogo(qual)}>
      {texto}
    </button>
  );

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo={produto.nome}
        subtitulo={tipoEInstituicao(produto)}
        voltarPara={arquivado ? '/investimentos/arquivados' : '/investimentos'}
        acoes={
          arquivado ? (
            <BotaoDesarquivar produto={produto} />
          ) : (
            <>
              {botao('aplicar', 'Aplicar', LINK_PRIMARIO)}
              {botao('resgatar', 'Resgatar')}
              {botao('editar', 'Editar')}
              {botao('arquivar', 'Arquivar')}
              {botao('excluir', 'Excluir')}
            </>
          )
        }
      />

      {arquivado && (
        <Nota>
          Produto arquivado: só para consulta. Ele não entra no total investido. Desarquive para
          voltar a usá-lo.
        </Nota>
      )}

      <ResumoDoProduto
        produto={produto}
        acao={!arquivado && botao('atualizar', 'Atualizar valor', LINK_PRIMARIO)}
      />

      {zerado && !arquivado && (
        <Nota>
          Este produto está zerado. Se não vai mais usar, você pode arquivar: o histórico continua
          guardado.
        </Nota>
      )}

      <HistoricoDoProduto produto={produto} />

      {dialogo === 'aplicar' && (
        <DialogoAplicar produto={produto} aoConcluir={fechar} aoCancelar={fechar} />
      )}
      {dialogo === 'resgatar' && <DialogoResgatar produto={produto} aoFechar={fechar} />}
      {dialogo === 'atualizar' && (
        <DialogoValor produto={produto} aoConcluir={fechar} aoCancelar={fechar} />
      )}
      {dialogo === 'editar' && <DialogoEditarProduto produto={produto} aoFechar={fechar} />}
      {(dialogo === 'arquivar' || dialogo === 'excluir') && (
        <DialogosDeSaida
          produto={produto}
          dialogo={dialogo}
          temMovimentacoes={produto.historico.some((item) => item.tipo !== 'VALOR')}
          aoSair={aoSair}
          aoTrocar={setDialogo}
          aoFechar={fechar}
        />
      )}
    </section>
  );
}

function BotaoDesarquivar({ produto }: { produto: InvestimentoDetalhado }) {
  const avisar = useAviso();
  const desarquivar = useDesarquivarInvestimento(produto.id, () =>
    avisar(`Produto ${produto.nome} desarquivado.`),
  );
  return (
    <div className="flex flex-col items-end gap-2">
      <button
        type="button"
        className={LINK_PRIMARIO}
        disabled={desarquivar.isPending}
        onClick={() => desarquivar.mutate()}
      >
        {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
      </button>
      {desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    </div>
  );
}
