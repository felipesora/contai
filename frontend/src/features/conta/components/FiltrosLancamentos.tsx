import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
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

export function FiltrosLancamentos({ filtros, opcoesConta, opcoesCategoria, aoMudar }: Props) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <CampoSelecao
        rotulo="Conta"
        value={filtros.conta ?? TODAS}
        onChange={(e) => aoMudar({ conta: e.target.value || null })}
        opcoes={[{ valor: TODAS, rotulo: 'Todas' }, ...opcoesConta]}
      />
      <CampoSelecao
        rotulo="Tipo"
        value={filtros.tipo ?? TODAS}
        onChange={(e) => aoMudar({ tipo: (e.target.value || null) as TipoFiltro | null })}
        opcoes={OPCOES_TIPO}
      />
      {/* Transferência e investimento não têm categoria: sem opções, o campo fica em "Todas" */}
      <CampoSelecao
        rotulo="Categoria"
        value={filtros.categoria ?? TODAS}
        onChange={(e) => aoMudar({ categoria: e.target.value || null })}
        opcoes={[{ valor: TODAS, rotulo: 'Todas' }, ...opcoesCategoria]}
        disabled={opcoesCategoria.length === 0}
      />
      <Campo
        rotulo="Buscar na descrição"
        type="search"
        placeholder="Ex.: feira"
        autoComplete="off"
        value={filtros.busca}
        onChange={(e) => aoMudar({ busca: e.target.value })}
      />
    </div>
  );
}
