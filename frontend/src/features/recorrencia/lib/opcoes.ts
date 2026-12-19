import type { Conta } from '@/api/contas';
import { NOMES_DOS_MESES } from '@/features/recorrencia/lib/descricoes';
import { formatarMes, somarMeses, type Mes } from '@/lib/mes';

type Opcao = { valor: string; rotulo: string };

/** Quantos meses à frente as listas de mês oferecem. */
const MESES_A_FRENTE = 24;

/**
 * Opções de conta: as ativas e, na edição, a atual mesmo arquivada. Sem ela, o select abriria em outra
 * conta, e salvar trocaria a conta sem a pessoa perceber. Na criação, com mais de uma conta, nenhuma vem
 * escolhida: a primeira opção pede a escolha.
 */
export function opcoesDeConta(
  ativas: Conta[],
  atual: { id: string; nome: string; arquivada: boolean } | null,
): Opcao[] {
  const opcoes = ativas.map((c) => ({ valor: c.id, rotulo: c.nome }));
  if (atual && !opcoes.some((o) => o.valor === atual.id)) {
    opcoes.unshift({
      valor: atual.id,
      rotulo: atual.arquivada ? `${atual.nome} (arquivada)` : atual.nome,
    });
  }
  const pedirEscolha = atual === null && ativas.length !== 1;
  return pedirEscolha ? [{ valor: '', rotulo: 'Escolha a conta' }, ...opcoes] : opcoes;
}

/** "Janeiro" a "Dezembro", com o valor de 1 a 12 em texto, como o select devolve. */
export const OPCOES_MES_DO_ANO: Opcao[] = NOMES_DOS_MESES.map((nome, indice) => ({
  valor: String(indice + 1),
  rotulo: nome[0].toUpperCase() + nome.slice(1),
}));

function mesesEntre(primeiro: Mes, ultimo: Mes): Opcao[] {
  const opcoes: Opcao[] = [];
  for (let mes = primeiro; mes <= ultimo; mes = somarMeses(mes, 1)) {
    const rotulo = formatarMes(mes);
    opcoes.push({ valor: mes, rotulo: rotulo[0].toUpperCase() + rotulo.slice(1) });
  }
  return opcoes;
}

/** O início é o mês atual ou um futuro (ADR 0026). */
export function opcoesDeInicio(mesAtual: Mes): Opcao[] {
  return mesesEntre(mesAtual, somarMeses(mesAtual, MESES_A_FRENTE));
}

/**
 * O último mês pode ser passado (os atrasados depois dele somem), mas não antes do início. O backend
 * recusa também o que fica antes do último mês confirmado: essa conferência fica com ele.
 */
export function opcoesDeUltimoMes(inicio: Mes, mesAtual: Mes): Opcao[] {
  const base = inicio > mesAtual ? inicio : mesAtual;
  return mesesEntre(inicio, somarMeses(base, MESES_A_FRENTE));
}

/** O mês atual, ou o início, se a recorrência ainda não começou. */
export function ultimoMesSugerido(inicio: Mes, mesAtual: Mes): Mes {
  return inicio > mesAtual ? inicio : mesAtual;
}
