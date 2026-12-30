import type { ComponentType } from 'react';
import {
  IconeCartoes,
  IconeCategorias,
  IconeContas,
  IconeInvestimentos,
  IconeLancamentos,
  IconePainel,
  IconePossoComprar,
  IconeRecorrencias,
} from '@/components/ui/Icones';

export type ItemMenu = { para: string; rotulo: string; Icone: ComponentType };

export const NOVO_LANCAMENTO = '/lancamentos/novo';
export const TELA_MAIS = '/mais';

export const PAINEL: ItemMenu = { para: '/', rotulo: 'Painel', Icone: IconePainel };
export const LANCAMENTOS: ItemMenu = {
  para: '/lancamentos',
  rotulo: 'Lançamentos',
  Icone: IconeLancamentos,
};
export const CARTOES: ItemMenu = { para: '/cartoes', rotulo: 'Cartões', Icone: IconeCartoes };
const RECORRENCIAS: ItemMenu = {
  para: '/recorrencias',
  rotulo: 'Recorrências',
  Icone: IconeRecorrencias,
};
const POSSO_COMPRAR: ItemMenu = {
  para: '/posso-comprar',
  rotulo: 'Posso comprar?',
  Icone: IconePossoComprar,
};
const CONTAS: ItemMenu = { para: '/contas', rotulo: 'Contas', Icone: IconeContas };
const INVESTIMENTOS: ItemMenu = {
  para: '/investimentos',
  rotulo: 'Investimentos',
  Icone: IconeInvestimentos,
};
const CATEGORIAS: ItemMenu = {
  para: '/categorias',
  rotulo: 'Categorias',
  Icone: IconeCategorias,
};

export const GRUPOS_DO_MENU: { nome: string; itens: ItemMenu[] }[] = [
  { nome: 'Dia a dia', itens: [PAINEL, LANCAMENTOS, RECORRENCIAS, POSSO_COMPRAR] },
  { nome: 'Meu dinheiro', itens: [CONTAS, CARTOES, INVESTIMENTOS] },
  { nome: 'Organização', itens: [CATEGORIAS] },
];

/** O que não cabe na barra do celular e fica na tela "Mais". */
export const ITENS_DO_MAIS: ItemMenu[] = [
  CONTAS,
  INVESTIMENTOS,
  RECORRENCIAS,
  POSSO_COMPRAR,
  CATEGORIAS,
];
