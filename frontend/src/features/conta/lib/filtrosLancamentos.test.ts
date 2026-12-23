import type { Categoria } from '@/api/categorias';
import { itemDoMesFalso } from '@/features/conta/test/dadosFalsos';
import {
  categoriasDoFiltro,
  filtrarLancamentos,
  lerFiltros,
  mudarFiltros,
  opcoesDeCategoria,
  opcoesDeConta,
  parametrosDosFiltros,
  SEM_FILTROS,
  temFiltro,
  type Filtros,
} from './filtrosLancamentos';

const nubank = { id: 'c-1', nome: 'Nubank', arquivada: false };
const inter = { id: 'c-2', nome: 'Inter', arquivada: false };
const tesouro = { id: 'c-3', nome: 'Tesouro', arquivada: false };
const antiga = { id: 'c-9', nome: 'Antiga', arquivada: true };

const mercado = { id: 'cat-m', nome: 'Mercado' };
const presentesDespesa = { id: 'cat-pd', nome: 'Presentes' };
const presentesReceita = { id: 'cat-pr', nome: 'Presentes' };

const salario = itemDoMesFalso({ id: 'salario', descricao: 'Salário', conta: nubank });
const feira = itemDoMesFalso({
  id: 'feira',
  tipo: 'DESPESA',
  valor: '-80.00',
  descricao: 'Feira da SAÚDE',
  conta: inter,
  categoria: mercado,
});
const semDescricao = itemDoMesFalso({
  id: 'sem-descricao',
  tipo: 'DESPESA',
  valor: '-10.00',
  descricao: null,
  conta: nubank,
});
const reserva = itemDoMesFalso({
  id: 'reserva',
  tipo: 'TRANSFERENCIA',
  transferenciaId: 't-1',
  valor: '300.00',
  descricao: 'Reserva',
  conta: nubank,
  contaDestino: inter,
});
const aporte = itemDoMesFalso({
  id: 'aporte',
  tipo: 'TRANSFERENCIA',
  transferenciaId: 't-2',
  natureza: 'INVESTIMENTO',
  produtoId: tesouro.id,
  valor: '500.00',
  descricao: 'Aporte',
  conta: nubank,
  contaDestino: tesouro,
});
// O resgate conta como transferência no filtro
const resgate = itemDoMesFalso({
  id: 'resgate',
  tipo: 'TRANSFERENCIA',
  transferenciaId: 't-3',
  valor: '200.00',
  descricao: 'Resgate',
  natureza: 'RESGATE',
  produtoId: tesouro.id,
  conta: tesouro,
  contaDestino: nubank,
});
const itens = [salario, feira, semDescricao, reserva, aporte, resgate];

const ids = (filtros: Partial<Filtros>) =>
  filtrarLancamentos(itens, { ...SEM_FILTROS, ...filtros }).map((i) => i.id);

describe('filtrarLancamentos', () => {
  it('sem filtro devolve tudo', () => {
    expect(ids({})).toEqual(itens.map((i) => i.id));
  });

  it('conta: vale a origem ou o destino da transferência', () => {
    expect(ids({ conta: 'c-2' })).toEqual(['feira', 'reserva']);
    expect(ids({ conta: 'c-3' })).toEqual(['aporte', 'resgate']);
  });

  it('tipo: investimento fica fora de "Transferência", e o resgate fica dentro', () => {
    expect(ids({ tipo: 'RECEITA' })).toEqual(['salario']);
    expect(ids({ tipo: 'DESPESA' })).toEqual(['feira', 'sem-descricao']);
    expect(ids({ tipo: 'TRANSFERENCIA' })).toEqual(['reserva', 'resgate']);
    expect(ids({ tipo: 'INVESTIMENTO' })).toEqual(['aporte']);
  });

  it('categoria: pelo id ou "Sem categoria", e transferência nunca aparece', () => {
    expect(ids({ categoria: 'cat-m' })).toEqual(['feira']);
    expect(ids({ categoria: 'sem' })).toEqual(['salario', 'sem-descricao']);
  });

  it('busca na descrição sem diferenciar acento nem maiúscula; sem descrição não aparece', () => {
    expect(ids({ busca: 'saude' })).toEqual(['feira']);
    expect(ids({ busca: '  SALÁRIO ' })).toEqual(['salario']);
    expect(ids({ busca: 'despesa' })).toEqual([]);
    expect(ids({ busca: '   ' })).toEqual(itens.map((i) => i.id));
  });

  it('os filtros valem juntos', () => {
    expect(ids({ conta: 'c-1', tipo: 'DESPESA' })).toEqual(['sem-descricao']);
    expect(ids({ conta: 'c-1', categoria: 'sem', busca: 'sal' })).toEqual(['salario']);
    expect(ids({ conta: 'c-2', tipo: 'RECEITA' })).toEqual([]);
  });
});

describe('opções dos filtros', () => {
  it('conta: as ativas e, com "(arquivada)", as arquivadas que aparecem no mês', () => {
    const doMes = [salario, itemDoMesFalso({ id: 'x', conta: nubank, contaDestino: antiga })];
    expect(opcoesDeConta([nubank, inter], doMes)).toEqual([
      { valor: 'c-1', rotulo: 'Nubank' },
      { valor: 'c-2', rotulo: 'Inter' },
      { valor: 'c-9', rotulo: 'Antiga (arquivada)' },
    ]);
  });

  it('conta: produto não é opção, ativo ou arquivado, nem na receita antiga dele', () => {
    const doMes = [
      aporte,
      resgate,
      { ...resgate, conta: { ...tesouro, arquivada: true } },
      itemDoMesFalso({ conta: tesouro, produtoId: tesouro.id }),
      // Entre dois produtos: nenhum dos dois é conta
      { ...aporte, natureza: null, conta: { id: 'c-4', nome: 'LCI', arquivada: false } },
    ];
    expect(opcoesDeConta([nubank], doMes)).toEqual([{ valor: 'c-1', rotulo: 'Nubank' }]);
  });

  it('conta: enquanto a lista não chega, a ativa não é dada como arquivada', () => {
    expect(opcoesDeConta([], [feira])).toEqual([{ valor: 'c-2', rotulo: 'Inter' }]);
  });

  const ativas: Categoria[] = [
    { ...mercado, tipo: 'DESPESA', arquivada: false },
    { ...presentesDespesa, tipo: 'DESPESA', arquivada: false },
    { ...presentesReceita, tipo: 'RECEITA', arquivada: false },
  ];
  const doMes = [
    itemDoMesFalso({ id: 'x', tipo: 'RECEITA', categoria: { id: 'cat-v', nome: 'Vendas' } }),
    feira,
  ];
  const categorias = categoriasDoFiltro(ativas, doMes);

  it('categoria sem tipo escolhido: "Sem categoria" e o tipo junto do nome', () => {
    expect(opcoesDeCategoria(categorias, null)).toEqual([
      { valor: 'sem', rotulo: 'Sem categoria' },
      { valor: 'cat-m', rotulo: 'Mercado (despesa)' },
      { valor: 'cat-pd', rotulo: 'Presentes (despesa)' },
      { valor: 'cat-pr', rotulo: 'Presentes (receita)' },
      { valor: 'cat-v', rotulo: 'Vendas (receita, arquivada)' },
    ]);
  });

  it('categoria com tipo: só as daquele tipo; transferência e investimento não têm', () => {
    expect(opcoesDeCategoria(categorias, 'RECEITA')).toEqual([
      { valor: 'sem', rotulo: 'Sem categoria' },
      { valor: 'cat-pr', rotulo: 'Presentes' },
      { valor: 'cat-v', rotulo: 'Vendas (arquivada)' },
    ]);
    expect(opcoesDeCategoria(categorias, 'TRANSFERENCIA')).toEqual([]);
    expect(opcoesDeCategoria(categorias, 'INVESTIMENTO')).toEqual([]);
  });
});

describe('filtros na URL', () => {
  const contas = [{ valor: 'c-1', rotulo: 'Nubank' }];
  const categorias = categoriasDoFiltro(
    [
      { ...mercado, tipo: 'DESPESA', arquivada: false },
      { ...presentesReceita, tipo: 'RECEITA', arquivada: false },
    ],
    [],
  );
  const ler = (url: string) => lerFiltros(new URLSearchParams(url), contas, categorias);

  it('lê os filtros válidos', () => {
    expect(ler('conta=c-1&tipo=DESPESA&categoria=cat-m&busca=feira')).toEqual({
      conta: 'c-1',
      tipo: 'DESPESA',
      categoria: 'cat-m',
      busca: 'feira',
    });
    expect(ler('categoria=sem')).toMatchObject({ categoria: 'sem' });
  });

  it('ignora valor inválido: tipo desconhecido, conta ou categoria que não existe, categoria de outro tipo', () => {
    expect(ler('tipo=SALDO_INICIAL&conta=c-x&categoria=cat-x')).toEqual(SEM_FILTROS);
    expect(ler('tipo=RECEITA&categoria=cat-m')).toEqual({ ...SEM_FILTROS, tipo: 'RECEITA' });
    expect(ler('tipo=TRANSFERENCIA&categoria=sem')).toEqual({
      ...SEM_FILTROS,
      tipo: 'TRANSFERENCIA',
    });
  });

  it('trocar o tipo volta a categoria para "Todas" quando ela perde o sentido', () => {
    const atuais: Filtros = { ...SEM_FILTROS, categoria: 'cat-m' };
    expect(mudarFiltros(atuais, { tipo: 'DESPESA' }, categorias).categoria).toBe('cat-m');
    expect(mudarFiltros(atuais, { tipo: 'RECEITA' }, categorias).categoria).toBeNull();
    expect(
      mudarFiltros({ ...SEM_FILTROS, categoria: 'sem' }, { tipo: 'INVESTIMENTO' }, categorias)
        .categoria,
    ).toBeNull();
  });

  it('só os filtros ligados vão para a URL', () => {
    expect(parametrosDosFiltros(SEM_FILTROS).toString()).toBe('');
    expect(parametrosDosFiltros({ ...SEM_FILTROS, tipo: 'DESPESA', busca: 'pão' }).toString()).toBe(
      'tipo=DESPESA&busca=p%C3%A3o',
    );
  });

  it('temFiltro ignora busca só com espaços', () => {
    expect(temFiltro(SEM_FILTROS)).toBe(false);
    expect(temFiltro({ ...SEM_FILTROS, busca: '  ' })).toBe(false);
    expect(temFiltro({ ...SEM_FILTROS, conta: 'c-1' })).toBe(true);
  });
});
