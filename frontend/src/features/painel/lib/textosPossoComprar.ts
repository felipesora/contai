import type { TomDoSelo } from '@/components/ui/Selo';
import type {
  EtapaDaConta,
  OpcaoDePagamento,
  RespostaDaCompra,
} from '@/features/painel/api/possoComprar';
import { diasEntre } from '@/lib/datas';
import { deCentavos, ehNegativo, negar, paraCentavos, type ValorApi } from '@/lib/dinheiro';
import { formatarDiaPorExtenso, formatarMoeda, formatarMoedaSemCentavos } from '@/lib/formatadores';

/*
 * As frases de "Posso comprar?". Nenhuma conta da regra é feita aqui: tudo vem da API (ADR 0031), menos a economia do
 * desconto, que é só a diferença entre os dois preços digitados.
 */

/** Acima disto, a data em que o dinheiro aperta está longe demais para ajudar. */
const DIAS_COM_DATA = 60;

export type RespostaPrincipal = { titulo: string; texto: string; tom: 'marca' | 'erro' };

const juntar = (...frases: (string | false | null | undefined)[]) =>
  frases.filter(Boolean).join(' ');

export function nomeDaOpcao({ parcelas }: Pick<OpcaoDePagamento, 'parcelas'>): string {
  return parcelas === 0 ? 'À vista' : `${parcelas}x`;
}

/** "à vista", "em 1x no cartão" ou "em 3x de R$ 666,68". */
export function formaDePagar({
  parcelas,
  valorDaPrimeiraParcela,
}: Pick<OpcaoDePagamento, 'parcelas' | 'valorDaPrimeiraParcela'>): string {
  if (parcelas === 0) return 'à vista';
  if (parcelas === 1 || !valorDaPrimeiraParcela) return `em ${parcelas}x no cartão`;
  return `em ${parcelas}x de ${formatarMoeda(valorDaPrimeiraParcela)}`;
}

export function opcaoEscolhida({ opcoes, recomendada }: RespostaDaCompra) {
  return opcoes.find(({ parcelas }) => parcelas === recomendada);
}

/** Com pouco tempo de uso, as projeções não descontam o gasto do dia a dia. Vale para qualquer situação. */
function conheceOGasto({ considerado }: RespostaDaCompra): boolean {
  return considerado.gastoDoDiaADiaMensal !== null;
}

/** @param valor o da compra, sem o desconto */
export function respostaPrincipal(
  resposta: RespostaDaCompra,
  valor: ValorApi,
  hoje: string,
): RespostaPrincipal {
  switch (resposta.situacao) {
    case 'SEM_RENDA':
      return {
        titulo: 'Ainda não consigo avaliar',
        texto: 'Falta saber quanto você recebe. Cadastre seu salário em Recorrências e volte aqui.',
        tom: 'marca',
      };
    case 'CONTA_NEGATIVA':
      return {
        titulo: 'Agora não',
        texto: `Mesmo sem essa compra, sua conta deve ficar negativa em ${formatarDiaPorExtenso(resposta.contaNegativaEm!, hoje)}.`,
        tom: 'erro',
      };
    case 'ESPERAR':
      return {
        titulo: 'Melhor esperar',
        texto: juntar(motivoDeEsperar(resposta), quandoCabe(resposta, hoje)),
        tom: 'erro',
      };
    case 'SO_MOSTRA':
      return { ...soMostra(opcaoEscolhida(resposta)!, hoje), tom: 'marca' };
    case 'RECOMENDA': {
      const escolhida = opcaoEscolhida(resposta)!;
      return {
        ...(escolhida.parcelas === 0
          ? recomendaAVista(resposta, escolhida, valor, hoje)
          : recomendaNoCartao(resposta, escolhida, hoje)),
        tom: 'marca',
      };
    }
  }
}

function motivoDeEsperar({ opcoes }: RespostaDaCompra): string {
  const noCartao = opcoes.filter(({ parcelas }) => parcelas > 0);
  return juntar(
    'À vista, a conta ficaria negativa.',
    noCartao.length > 0 &&
      (noCartao.some(({ impedimento }) => impedimento === 'LIMITE')
        ? 'No cartão, a compra passa do limite disponível.'
        : 'Parcelada, ela pesa demais na sua renda ou no seu saldo.'),
  );
}

function quandoCabe(resposta: RespostaDaCompra, hoje: string): string {
  if (resposta.cabeAVistaEm) {
    return `Pelo que está cadastrado, dá para pagar à vista a partir de ${formatarDiaPorExtenso(resposta.cabeAVistaEm, hoje)}.`;
  }
  return conheceOGasto(resposta)
    ? 'Também não encontrei uma data nos próximos 6 meses em que ela caiba à vista.'
    : 'Ainda não sei dizer quando vai caber, porque conheço pouco dos seus gastos.';
}

function soMostra(escolhida: OpcaoDePagamento, hoje: string) {
  const noCartao = escolhida.parcelas > 0;
  const nome = noCartao ? `Em ${nomeDaOpcao(escolhida)}` : nomeDaOpcao(escolhida);
  const ateQuando =
    diasEntre(hoje, escolhida.sobraAte) <= DIAS_COM_DATA
      ? `até ${formatarDiaPorExtenso(escolhida.sobraAte, hoje)}`
      : 'em média, nos próximos meses';
  return {
    titulo: `${nome}, sobram ${formatarMoedaSemCentavos(escolhida.sobraPorDia)} por dia`,
    texto: juntar(
      `É o que resta para mercado, transporte, lazer e o resto, ${ateQuando}.`,
      noCartao && 'À vista não cabe.',
      'Se for pouco para você, espere. Com 30 dias de uso, eu passo a recomendar.',
    ),
  };
}

function recomendaAVista(
  { rendimentoParcelando: rendimento }: RespostaDaCompra,
  escolhida: OpcaoDePagamento,
  valor: ValorApi,
  hoje: string,
) {
  const economia = paraCentavos(valor) - paraCentavos(escolhida.total);
  return {
    titulo: 'Pode comprar à vista',
    texto: juntar(
      economia > 0n && `Você economiza ${formatarMoeda(deCentavos(economia))} com o desconto.`,
      `No dia com menor saldo, ${formatarDiaPorExtenso(escolhida.dataDoMenorSaldo, hoje)}, ainda sobram ${formatarMoeda(escolhida.menorSaldo)} na conta.`,
      rendimento &&
        `Parcelar em ${rendimento.parcelas}x renderia cerca de ${formatarMoedaSemCentavos(rendimento.valor)} a mais, só se o dinheiro ficar aplicado.`,
    ),
  };
}

function recomendaNoCartao(
  { opcoes }: RespostaDaCompra,
  escolhida: OpcaoDePagamento,
  hoje: string,
) {
  const { parcelas } = escolhida;
  const aVista = opcoes.find((opcao) => opcao.parcelas === 0);
  const umaAMenos = opcoes.find((opcao) => opcao.parcelas > 0 && opcao.parcelas === parcelas - 1);
  return {
    titulo: `Melhor ${formaDePagar(escolhida)}`,
    texto: juntar(
      aVista?.impedimento && 'À vista, a conta ficaria negativa.',
      aVista?.apertada &&
        `À vista até cabe, mas sobrariam só ${formatarMoeda(aVista.menorSaldo)} em ${formatarDiaPorExtenso(aVista.dataDoMenorSaldo, hoje)}.`,
      umaAMenos?.impedimento === 'RENDA' &&
        `Em ${umaAMenos.parcelas}x, ${umaAMenos.parcelas === 1 ? 'a fatura pesaria' : 'as parcelas pesariam'} mais de 30% da sua renda.`,
      opcoes.some((opcao) => opcao.parcelas > parcelas && !opcao.impedimento) &&
        'Mais parcelas também cabem, mas não precisa.',
    ),
  };
}

export type AvisoDaCompra = { chave: string; texto: string; comLink?: boolean };

export function avisosDaCompra({
  situacao,
  avisos,
  considerado,
}: RespostaDaCompra): AvisoDaCompra[] {
  if (situacao === 'SEM_RENDA') return [];
  const textos = {
    POUCO_USO: `Baseado em só ${considerado.diasDeUso} dias de gastos. Use como referência, não como certeza.`,
    GASTO_BAIXO: `Você registrou só ${formatarMoeda(considerado.gastoDoDiaADiaMensal ?? '0.00')} por mês de gastos do dia a dia. Se gasta mais do que isso, esta resposta está otimista.`,
    APERTADO:
      'Cabe, mas fica apertado: no dia com menor saldo, sobra menos do que você costuma gastar em uma semana.',
    RECEITA_ATRASADA:
      'Você tem uma receita atrasada, que não entrou na conta. Se ela já caiu, confirme em Recorrências.',
  };
  const lista: AvisoDaCompra[] = avisos.map((aviso) => ({
    chave: aviso,
    texto: textos[aviso],
    comLink: aviso === 'RECEITA_ATRASADA',
  }));
  if (situacao !== 'SO_MOSTRA') return lista;
  const soMostra = `Ainda conheço pouco dos seus gastos: ${tempoDeUso(considerado.diasDeUso)}. Por isso mostro a conta, sem recomendar.`;
  return [{ chave: 'SO_MOSTRA', texto: soMostra }, ...lista];
}

function tempoDeUso(dias: number): string {
  if (dias === 0) return 'você começou a usar hoje';
  return dias === 1 ? 'é só 1 dia de uso' : `são só ${dias} dias de uso`;
}

const SELO_DO_IMPEDIMENTO = {
  SALDO: 'Falta saldo',
  RENDA: 'Pesa na renda',
  LIMITE: 'Passa do limite',
} as const;

export function seloDaOpcao(
  opcao: OpcaoDePagamento,
  { situacao, recomendada }: Pick<RespostaDaCompra, 'situacao' | 'recomendada'>,
): { texto: string; tom: TomDoSelo } {
  if (opcao.impedimento) return { texto: SELO_DO_IMPEDIMENTO[opcao.impedimento], tom: 'erro' };
  if (situacao === 'RECOMENDA' && opcao.parcelas === recomendada) {
    return { texto: 'Melhor opção', tom: 'marca' };
  }
  return opcao.apertada ? { texto: 'Apertado', tom: 'alerta' } : { texto: 'Cabe', tom: 'sucesso' };
}

/** "R$ 666,68 por mês"; em 1x e à vista, só o valor. */
export function precoDaOpcao(opcao: OpcaoDePagamento): string {
  if (opcao.parcelas === 0 || !opcao.valorDaPrimeiraParcela) return formatarMoeda(opcao.total);
  return `${formatarMoeda(opcao.valorDaPrimeiraParcela)}${opcao.parcelas > 1 ? ' por mês' : ''}`;
}

/**
 * "Somando todas as parcelas, 24% da renda": o percentual inclui as que a pessoa já tem. Null à vista e com os valores
 * ocultos: com o valor que a pessoa digitou, ele diria quanto ela ganha. Arredonda para cima, para 30,1% não aparecer
 * como 30% e estar impedido.
 */
export function pesoNaRenda(opcao: OpcaoDePagamento, ocultos: boolean): string | null {
  return ocultos || opcao.percentualDaRenda === null
    ? null
    : `Somando todas as parcelas, ${Math.ceil(opcao.percentualDaRenda)}% da renda`;
}

/** O que esta compra tira numa etapa. Null se ela não muda nada ali, como à vista depois da primeira etapa. */
export function rotuloDaCompra(
  { parcelas, conta }: Pick<OpcaoDePagamento, 'parcelas' | 'conta'>,
  indice: number,
  hoje: string,
): string | null {
  const primeira = indice === 0;
  const pagas = conta.etapas[indice].parcelasPagas;
  if (pagas === null) return primeira ? 'Esta compra' : null;

  const antes = primeira ? 0 : (conta.etapas[indice - 1].parcelasPagas ?? 0);
  if (pagas === antes) {
    return primeira && conta.vencimentoDaPrimeiraParcela
      ? `Esta compra (a 1ª parcela sai em ${formatarDiaPorExtenso(conta.vencimentoDaPrimeiraParcela, hoje)})`
      : null;
  }
  if (pagas - antes === parcelas) return 'Esta compra';
  const quais = pagas - antes === 1 ? `${pagas}ª` : `${antes + 1}ª a ${pagas}ª`;
  return `Esta compra (${quais} de ${parcelas} parcelas)`;
}

export function rotuloDaSobra(
  { sobra, ate, vesperaDeReceber }: EtapaDaConta,
  hoje: string,
): string {
  const data = formatarDiaPorExtenso(ate, hoje);
  if (ehNegativo(sobra)) return `Falta em ${data}`;
  return `Sobra até ${data}${vesperaDeReceber ? ', véspera de receber' : ''}`;
}

export function rotuloDoQueFalta({ parcelasAPagar }: OpcaoDePagamento['conta']): string {
  return `Depois disso, ainda falta pagar ${parcelasAPagar} ${parcelasAPagar === 1 ? 'parcela' : 'parcelas'}`;
}

/** O dia mais apertado da opção, em uma frase. É sempre uma das datas da conta. */
export function destaqueDaConta(
  opcao: OpcaoDePagamento,
  hoje: string,
): { titulo: string; texto: string } {
  const { impedimento, conta, menorSaldo, sobraPorDia, sobraAte } = opcao;
  const menorEm = formatarDiaPorExtenso(opcao.dataDoMenorSaldo, hoje);
  if (impedimento === 'SALDO') {
    return {
      titulo: `Faltam ${formatarMoeda(ehNegativo(menorSaldo) ? negar(menorSaldo) : menorSaldo)}`,
      texto: `A conta ficaria negativa em ${menorEm}.`,
    };
  }
  if (conta.etapas[0].gastoDoDiaADia === null) {
    const dias = diasEntre(hoje, sobraAte);
    return {
      titulo: `Dá ${formatarMoedaSemCentavos(sobraPorDia)} por dia, por ${dias} ${dias === 1 ? 'dia' : 'dias'}`,
      texto: `Para mercado, transporte, lazer e o resto, até ${formatarDiaPorExtenso(sobraAte, hoje)}.`,
    };
  }
  return {
    titulo: `Sobram ${formatarMoeda(menorSaldo)}`,
    texto: `Em ${menorEm}, já com seus gastos do dia a dia descontados.`,
  };
}

/** O que a linha mostra em destaque e, quando há, a data embaixo. */
export function saldoDaOpcao(
  opcao: OpcaoDePagamento,
  situacao: RespostaDaCompra['situacao'],
  hoje: string,
): { texto: string; data: string | null } {
  if (situacao !== 'SO_MOSTRA') {
    return {
      texto: `Menor saldo: ${formatarMoeda(opcao.menorSaldo)}`,
      data: `em ${formatarDiaPorExtenso(opcao.dataDoMenorSaldo, hoje)}`,
    };
  }
  return {
    texto:
      opcao.impedimento === 'SALDO'
        ? 'Conta negativa'
        : `Sobram ${formatarMoedaSemCentavos(opcao.sobraPorDia)} por dia`,
    data: null,
  };
}
