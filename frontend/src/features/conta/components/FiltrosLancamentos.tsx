import { useId, useState } from 'react';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { LINK_SECUNDARIO } from '@/lib/estilos';
import type { Filtros, Opcao, TipoFiltro } from '@/features/conta/lib/filtrosLancamentos';

const TODAS = '';

const OPCOES_TIPO: { valor: TipoFiltro | typeof TODAS; rotulo: string }[] = [
  { valor: TODAS, rotulo: 'Todos' },
  { valor: 'RECEITA', rotulo: 'Receita' },
  { valor: 'DESPESA', rotulo: 'Despesa' },
  { valor: 'TRANSFERENCIA', rotulo: 'Transferência' },
  { valor: 'INVESTIMENTO', rotulo: 'Investimento' },
];

type Props = {
  filtros: Filtros;
  opcoesConta: Opcao[];
  opcoesCategoria: Opcao[];
  aoMudar: (mudanca: Partial<Filtros>) => void;
};

/**
 * No celular (abaixo de md, onde a barra de baixo aparece), só a busca fica à vista: os outros filtros ocupariam a
 * primeira tela inteira. O botão conta os que estão ligados, para nenhum ficar escondido sem a pessoa saber.
 */
export function FiltrosLancamentos({ filtros, opcoesConta, opcoesCategoria, aoMudar }: Props) {
  const [aberto, setAberto] = useState(false);
  const idTipo = useId();
  const idContaECategoria = useId();
  const ligados = [filtros.tipo, filtros.conta, filtros.categoria].filter(Boolean).length;
  const recolhido = aberto ? '' : 'max-md:hidden';

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-4 xl:flex-row">
        <div className="flex min-w-0 flex-1 items-end gap-2">
          <div className="min-w-0 flex-1">
            <Campo
              rotulo="Buscar na descrição"
              type="search"
              placeholder="Ex.: feira"
              autoComplete="off"
              value={filtros.busca}
              onChange={(e) => aoMudar({ busca: e.target.value })}
            />
          </div>
          <button
            type="button"
            aria-expanded={aberto}
            aria-controls={`${idTipo} ${idContaECategoria}`}
            className={`${LINK_SECUNDARIO} shrink-0 md:hidden`}
            onClick={() => setAberto(!aberto)}
          >
            {ligados > 0 ? `Filtros (${ligados})` : 'Filtros'}
          </button>
        </div>
        {/* Largura para "Transferência" caber com folga: os botões dividem o espaço por igual */}
        <div id={idTipo} className={`xl:w-150 ${recolhido}`}>
          <GrupoOpcoes
            legenda="Tipo"
            opcoes={OPCOES_TIPO}
            valor={filtros.tipo ?? TODAS}
            aoMudar={(tipo) => aoMudar({ tipo: tipo || null })}
          />
        </div>
      </div>
      <div id={idContaECategoria} className={`grid gap-4 sm:grid-cols-2 ${recolhido}`}>
        <CampoSelecao
          rotulo="Conta"
          value={filtros.conta ?? TODAS}
          onChange={(e) => aoMudar({ conta: e.target.value || null })}
          opcoes={[{ valor: TODAS, rotulo: 'Todas' }, ...opcoesConta]}
        />
        {/* Transferência e investimento não têm categoria: sem opções, o campo fica em "Todas" */}
        <CampoSelecao
          rotulo="Categoria"
          value={filtros.categoria ?? TODAS}
          onChange={(e) => aoMudar({ categoria: e.target.value || null })}
          opcoes={[{ valor: TODAS, rotulo: 'Todas' }, ...opcoesCategoria]}
          disabled={opcoesCategoria.length === 0}
        />
      </div>
    </div>
  );
}
