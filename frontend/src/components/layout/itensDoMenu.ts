import type { ComponentType } from 'react';
import {
  IconeCartoes,
  IconeCategorias,
  IconeContas,
  IconeLancamentos,
  IconePainel,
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
const CONTAS: ItemMenu = { para: '/contas', rotulo: 'Contas', Icone: IconeContas };
const CATEGORIAS: ItemMenu = {
  para: '/categorias',
  rotulo: 'Categorias',
  Icone: IconeCategorias,
};

export const GRUPOS_DO_MENU: { nome: string; itens: ItemMenu[] }[] = [
  { nome: 'Dia a dia', itens: [PAINEL, LANCAMENTOS, RECORRENCIAS] },
  { nome: 'Meu dinheiro', itens: [CONTAS, CARTOES] },
  { nome: 'Organização', itens: [CATEGORIAS] },
];

/** O que não cabe na barra do celular e fica na tela "Mais". */
export const ITENS_DO_MAIS: ItemMenu[] = [CONTAS, RECORRENCIAS, CATEGORIAS];
