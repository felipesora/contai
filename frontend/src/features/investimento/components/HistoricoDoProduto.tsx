import { DialogoEditarMovimentacao } from '@/components/dialogos/DialogoEditarMovimentacao';
import { DialogoExcluirMovimentacao } from '@/components/dialogos/DialogoExcluirMovimentacao';
import { BlocoDeIcone } from '@/components/ui/BlocoDeIcone';
import { Card } from '@/components/ui/Card';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { ListaPorDia } from '@/components/ui/ListaPorDia';
import { Valor } from '@/components/ui/Valor';
import type {
  InvestimentoDetalhado,
  ItemDoHistorico,
} from '@/features/investimento/api/investimentos';
import { DialogoExcluirRegistro } from '@/features/investimento/components/DialogoExcluirRegistro';
import { DialogoValor } from '@/features/investimento/components/DialogoValor';
import { Variacao } from '@/features/investimento/components/Variacao';
import { comSinal } from '@/features/investimento/lib/previas';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { paraCentavos } from '@/lib/dinheiro';
import { ACAO_DA_LINHA } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';

type DialogoAberto = { acao: 'editar' | 'excluir'; item: ItemDoHistorico };

/** Do mais novo para o mais antigo, como a API manda, e no fim o que já estava aplicado no cadastro. */
export function HistoricoDoProduto({ produto }: { produto: InvestimentoDetalhado }) {
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<DialogoAberto>();
  const { historico, aplicadoInicial, arquivado } = produto;
  const jaEstavaAplicado = paraCentavos(aplicadoInicial) !== 0n;

  return (
    <div className="space-y-3">
      <h2 ref={tituloDaLista} tabIndex={-1} className="text-lg font-semibold">
        Histórico
      </h2>
      {historico.length === 0 && !jaEstavaAplicado && (
        <p className="text-texto-suave">Nenhuma movimentação ainda.</p>
      )}
      <div className="space-y-5">
        <ListaPorDia itens={historico} dataDe={(item) => item.data}>
          {(item) => (
            <LinhaDoHistorico
              key={item.id}
              item={item}
              comAcoes={!arquivado && !item.conta?.arquivada}
              aoAbrir={(acao) => abrir({ acao, item })}
            />
          )}
        </ListaPorDia>
        {jaEstavaAplicado && (
          <Card como="ul" aria-label="Antes do ContAI">
            <LinhaDeLista
              icone={<BlocoDeIcone d="M6 21V4M6 5h12l-3 4 3 4H6" cor="bg-cat-neutra" />}
              titulo="Já estava aplicado"
              detalhe="Informado no cadastro. Não saiu de nenhuma conta do ContAI."
              valor={<Valor valor={aplicadoInicial} neutro />}
            />
          </Card>
        )}
      </div>

      {dialogo && (
        <DialogoDoItem
          {...dialogo}
          produto={produto}
          aoCancelar={fechar}
          aoExcluir={concluir}
          // Com outra data, a linha vai para o card de outro dia, e o botão que abriu o diálogo sai da tela
          aoEditar={(data) => (data === dialogo.item.data ? fechar() : concluir())}
        />
      )}
    </div>
  );
}

type PropsDialogo = DialogoAberto & {
  produto: InvestimentoDetalhado;
  aoCancelar: () => void;
  aoExcluir: () => void;
  aoEditar: (data: string) => void;
};

function DialogoDoItem({ acao, item, produto, aoCancelar, aoExcluir, aoEditar }: PropsDialogo) {
  if (item.tipo === 'APLICACAO' || item.tipo === 'RESGATE') {
    const movimentacao = {
      ...item,
      tipo: item.tipo,
      transferenciaId: item.transferenciaId!,
      nomeDoProduto: produto.nome,
    };
    return acao === 'editar' ? (
      <DialogoEditarMovimentacao
        produtoId={produto.id}
        movimentacao={movimentacao}
        aoConcluir={aoEditar}
        aoCancelar={aoCancelar}
      />
    ) : (
      <DialogoExcluirMovimentacao
        produtoId={produto.id}
        movimentacao={movimentacao}
        aoConcluir={aoExcluir}
        aoCancelar={aoCancelar}
      />
    );
  }
  return acao === 'editar' ? (
    <DialogoValor produto={produto} item={item} aoConcluir={aoEditar} aoCancelar={aoCancelar} />
  ) : (
    <DialogoExcluirRegistro
      produtoId={produto.id}
      item={item}
      aoConcluir={aoExcluir}
      aoCancelar={aoCancelar}
    />
  );
}

const APARENCIA: Record<ItemDoHistorico['tipo'], { nome: string; d: string; cor: string }> = {
  APLICACAO: { nome: 'Aplicação', d: 'M12 4v13M6 12l6 6 6-6M4 21h16', cor: 'bg-cat-rendimentos' },
  RESGATE: { nome: 'Resgate', d: 'M12 18V5M6 10l6-6 6 6M4 21h16', cor: 'bg-cat-salario' },
  VALOR: { nome: 'Valor atualizado', d: 'M4 20h16M7 16v-4M12 16V8M17 16V4', cor: 'bg-cat-neutra' },
  RECEITA: { nome: 'Receita', d: 'M12 5v14M5 12h14', cor: 'bg-cat-neutra' },
  DESPESA: { nome: 'Despesa', d: 'M5 12h14', cor: 'bg-cat-neutra' },
};

type PropsLinha = {
  item: ItemDoHistorico;
  comAcoes: boolean;
  aoAbrir: (acao: DialogoAberto['acao']) => void;
};

function LinhaDoHistorico({ item, comAcoes, aoAbrir }: PropsLinha) {
  const { nome, d, cor } = APARENCIA[item.tipo];
  // O dia está no título do card, mas quem ouve só os botões precisa dele
  const nomeCompleto = `${nome} de ${formatarData(item.data)}`;
  const antigo = item.tipo === 'RECEITA' || item.tipo === 'DESPESA';

  return (
    <LinhaDeLista
      icone={<BlocoDeIcone d={d} cor={cor} />}
      titulo={nome}
      detalhe={
        item.tipo === 'VALOR' && item.variacao !== null ? (
          <Variacao valor={item.variacao}>desde a informação anterior</Variacao>
        ) : (
          [
            item.conta &&
              `${item.tipo === 'APLICACAO' ? 'Saiu de' : 'Entrou em'} ${item.conta.nome}`,
            item.descricao,
          ]
            .filter(Boolean)
            .join(' · ')
        )
      }
      valor={<Valor valor={comSinal(item)} neutro comSinal={item.tipo !== 'VALOR'} />}
      acoes={
        comAcoes && (
          <>
            {!antigo && (
              <button
                type="button"
                aria-label={`Editar ${nomeCompleto}`}
                className={ACAO_DA_LINHA}
                onClick={() => aoAbrir('editar')}
              >
                <IconeEditar />
              </button>
            )}
            <button
              type="button"
              aria-label={`Excluir ${nomeCompleto}`}
              className={`${ACAO_DA_LINHA} hover:text-erro`}
              onClick={() => aoAbrir('excluir')}
            >
              <IconeExcluir />
            </button>
          </>
        )
      }
    />
  );
}
