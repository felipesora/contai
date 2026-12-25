import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import {
  ROTAS_AUTH,
  ROTAS_CARTOES,
  ROTAS_INVESTIMENTOS,
  ROTAS_PAINEL,
  ROTAS_RECORRENCIAS,
} from '@/api/rotas';
import { TOTAL } from '@/features/investimento/test/backendInvestimentos';
import type { Vencimento } from '@/features/painel/api/painel';
import {
  backendPainel,
  buscas,
  saldosFalsos,
  vencimentoFalso,
} from '@/features/painel/test/backendPainel';
import type { Mes } from '@/lib/mes';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

const MES = '2026-12' as Mes;
const irPara = (instante: string) => vi.setSystemTime(new Date(instante));

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] });
  irPara('2026-12-25T15:00:00Z');
  localStorage.clear();
  jaViuBoasVindas('1');
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.useRealTimers();
  act(() => ocultarValores(false));
  localStorage.clear();
});

function jaViuBoasVindas(usuarioId: string) {
  localStorage.setItem(`contai.carteira-boas-vindas.${usuarioId}`, 'sim');
}

function conta(nome: string, data: string, dados: Partial<Vencimento> = {}) {
  return vencimentoFalso({
    nome,
    data,
    valor: '-100.00',
    recorrenciaId: `r-${nome}`,
    mesReferencia: data.slice(0, 7) as Mes,
    ...dados,
  });
}

const luz = conta('Luz', '2026-12-18', { atrasado: true });
const academia = conta('Academia', '2026-12-28');
const condominio = conta('Condomínio', '2026-12-31');
const aluguel = conta('Aluguel', '2027-01-11');
const salario = conta('Salário', '2026-12-28', { movimento: 'RECEITA', valor: '900.00' });
const netflix = conta('Netflix', '2026-12-27', {
  conta: null,
  cartao: { id: 'k-1', nome: 'Inter' },
});
const fatura = conta('Fatura Inter', '2026-12-28', {
  tipo: 'FATURA',
  cartao: { id: 'k-1', nome: 'Inter' },
  recorrenciaId: null,
  acao: 'PAGAR',
});

/** Os vencimentos podem mudar durante o teste, e confirmar ou pagar tira o item da lista, como no backend. */
function abrir(vencimentos: Vencimento[], opcoes: Parameters<typeof backendPainel>[0] = {}) {
  const estado = { vencimentos };
  const escrita = (item: Vencimento) => () => {
    estado.vencimentos = estado.vencimentos.filter((outro) => outro !== item);
    return Response.json({}, { status: 201 });
  };
  const escritas = Object.fromEntries(
    vencimentos.map((item) => [
      item.tipo === 'FATURA'
        ? ROTAS_CARTOES.pagar(item.cartao!.id, item.mesReferencia)
        : ROTAS_RECORRENCIAS.previsto(item.recorrenciaId!, item.mesReferencia, 'confirmar'),
      escrita(item),
    ]),
  );
  const backend = backendPainel({
    vencimentos: () => Response.json(estado.vencimentos),
    ...opcoes,
    extras: { ...escritas, ...opcoes.extras },
  });
  return { ...backend, estado, ...renderComApp(<App />) };
}

const NOME = { name: 'Resumo das contas' };
const carteira = () => screen.findByRole('region', NOME);
const semCarteira = () => expect(screen.queryByRole('region', NOME)).not.toBeInTheDocument();
/** Os saldos e os vencimentos já chegaram: se a carteira fosse aparecer, já estaria na tela. */
const carregou = async () => {
  await screen.findByRole('region', { name: 'Saldo atual' });
  await waitFor(() => expect(screen.queryByText(/^Carregando/)).not.toBeInTheDocument());
};
const titulo = () => screen.getByRole('heading', { name: 'Painel', level: 1 });
const fechar = async () =>
  userEvent.click(within(await carteira()).getByRole('button', { name: 'Fechar por hoje' }));

async function agir(onde: HTMLElement, botao: string, noDialogo = botao) {
  await userEvent.click(within(onde).getByRole('button', { name: botao }));
  const dialogo = screen.getByRole('dialog');
  if (botao !== 'Confirmar na fatura') {
    await within(dialogo).findByRole('option', { name: 'Nubank' });
  }
  await userEvent.click(within(dialogo).getByRole('button', { name: noDialogo }));
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
}

const linha = async (nome: string) =>
  within(await screen.findByRole('list', { name: 'Próximos vencimentos' }))
    .getAllByRole('listitem')
    .find((li) => within(li).queryByText(nome) !== null)!;

describe('lugar e dados', () => {
  it('fica acima dos saldos no mês atual, e some em mês passado e futuro', async () => {
    abrir([academia]);
    const card = await carteira();
    expect(card).toHaveTextContent('Academia vence segunda-feira');
    const saldo = await screen.findByRole('region', { name: 'Saldo atual' });
    expect(card.compareDocumentPosition(saldo)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await carregou();
    semCarteira();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await carteira();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await carregou();
    semCarteira();
  });

  it('não faz nenhuma busca a mais, nem ao trocar de mês ou voltar ao painel', async () => {
    const { fetchMock } = abrir([academia]);
    await carteira();
    await carregou();
    const sessoes = buscas(fetchMock, ROTAS_AUTH.me);
    expect(buscas(fetchMock, ROTAS_PAINEL.vencimentos)).toBe(1);
    expect(buscas(fetchMock, ROTAS_PAINEL.saldos(MES))).toBe(1);

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await carregou();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await carteira();
    expect(buscas(fetchMock, ROTAS_PAINEL.vencimentos)).toBe(1);
    // O segundo é o da troca de mês, que o card de saldos já fazia
    expect(buscas(fetchMock, ROTAS_PAINEL.saldos(MES))).toBe(2);

    await userEvent.click(screen.getAllByRole('link', { name: 'Contas' })[0]);
    await screen.findByRole('heading', { name: 'Contas', level: 1 });
    await userEvent.click(screen.getAllByRole('link', { name: 'Painel' })[0]);
    await carteira();
    expect(buscas(fetchMock, ROTAS_AUTH.me)).toBe(sessoes);
  });

  it('o previsto de outro mês não vira aviso de que vai faltar', async () => {
    let responder = () => {};
    let pedidos = 0;
    const previsto = (saldo: string) => ({ ...saldosFalsos(MES).previsto!, saldo });
    abrir([], {
      saldos: (mes) => {
        if (mes !== MES) return Response.json(saldosFalsos(mes, { previsto: previsto('-50.00') }));
        pedidos++;
        return new Promise<Response>((resolver) => {
          responder = () => resolver(Response.json(saldosFalsos(MES)));
        }) as unknown as Response;
      },
    });
    // Sai do mês atual antes de ele responder: na volta, só existe o previsto do mês seguinte
    await screen.findByText('Carregando saldos…');
    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await waitFor(async () =>
      expect(await screen.findByRole('region', { name: 'Saldo previsto' })).toHaveTextContent(
        '-R$ 50,00',
      ),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await screen.findByText('Carregando saldo previsto…');
    expect(pedidos).toBeGreaterThan(0);
    semCarteira();
    expect(screen.queryByText(/vão faltar|não cobre/)).not.toBeInTheDocument();
    act(() => responder());
    expect(await carteira()).toHaveTextContent('Nenhuma conta para pagar nos próximos 30 dias.');
  });

  it('não aparece no convite de criar a primeira conta', async () => {
    abrir([], {
      contas: [],
      extras: {
        [ROTAS_INVESTIMENTOS.investimentos]: () => Response.json({ total: TOTAL, produtos: [] }),
      },
    });
    await screen.findByRole('link', { name: 'Criar a primeira conta' });
    semCarteira();
  });

  it.each([
    ['vencimentos', { vencimentos: () => erroJson(500, 'Falhou') }, 'Saldo atual'],
    ['saldos', { saldos: () => erroJson(500, 'Falhou') }, null],
  ])('erro nos %s: sem carteira, e o resto aparece', async (_, opcoes, regiao) => {
    abrir([academia], opcoes);
    expect(await screen.findAllByRole('alert')).toHaveLength(1);
    if (regiao) expect(await screen.findByRole('region', { name: regiao })).toBeInTheDocument();
    else expect(await linha('Academia')).toBeInTheDocument();
    semCarteira();
  });

  it('com os valores ocultos, nenhum dinheiro e nunca o aviso de que vai faltar', async () => {
    const saldos = (mes: Mes) =>
      Response.json(
        saldosFalsos(mes, { previsto: { ...saldosFalsos(mes).previsto!, saldo: '-50.00' } }),
      );
    abrir([condominio], { saldos });
    expect(await carteira()).toHaveTextContent('O saldo não cobre dezembro: faltam R$ 50,00.');
    await userEvent.click(screen.getByRole('button', { name: 'Ocultar valores' }));
    expect(await carteira()).toHaveTextContent('Contas em dia. A próxima vence em 31/12.');
    expect(await carteira()).not.toHaveTextContent('R$');
  });

  it('com os valores ocultos, a conta vencendo aparece sem o valor', async () => {
    act(() => ocultarValores(true));
    abrir([academia]);
    expect(await carteira()).toHaveTextContent('Academia vence segunda-feira, R$ ••••.');
    expect(await carteira()).not.toHaveTextContent(/\d/);
  });

  it('o texto não é anunciado sozinho: quem anuncia é o aviso', async () => {
    abrir([academia]);
    const card = await carteira();
    expect(card.closest('[role="status"], [aria-live]')).toBeNull();
    expect(card.querySelector('[role="status"], [aria-live]')).toBeNull();
  });
});

describe('pagar', () => {
  it('"Paguei" pela carteira cria o lançamento, mostra PAGA e leva o foco ao título', async () => {
    const { corpos } = abrir([academia, condominio]);
    await agir(await carteira(), 'Paguei');
    expect(corpos[ROTAS_RECORRENCIAS.previsto('r-Academia', MES, 'confirmar')]).toEqual({
      valor: '-100.00',
      data: '2026-12-25',
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
    expect(await carteira()).toHaveTextContent(
      'Academia: pagamento confirmado. Falta 1 conta em dezembro.',
    );
    expect(screen.getByText('Academia: pagamento confirmado.')).toBeInTheDocument();
    expect(titulo()).toHaveFocus();
  });

  it('"Pagar fatura" pela carteira', async () => {
    const { corpos } = abrir([fatura]);
    await agir(await carteira(), 'Pagar fatura');
    expect(corpos[ROTAS_CARTOES.pagar('k-1', MES)]).toMatchObject({ total: '-100.00' });
    expect(await carteira()).toHaveTextContent(
      'Fatura Inter: pagamento confirmado. Nenhuma conta a pagar até o fim de dezembro.',
    );
  });

  it('pagar pela lista também muda a carteira, até sair do painel', async () => {
    abrir([academia, condominio]);
    await carteira();
    await agir(await linha('Condomínio'), 'Paguei');
    expect(await carteira()).toHaveTextContent('Condomínio: pagamento confirmado.');

    await userEvent.click(screen.getAllByRole('link', { name: 'Contas' })[0]);
    await screen.findByRole('heading', { name: 'Contas', level: 1 });
    await userEvent.click(screen.getAllByRole('link', { name: 'Painel' })[0]);
    expect(await carteira()).toHaveTextContent('Academia vence');
  });

  it.each([
    ['Recebi', salario, 'Salário: recebimento confirmado.'],
    ['Confirmar na fatura', netflix, 'Netflix: compra confirmada na fatura.'],
  ])('"%s" não muda a carteira', async (botao, item, aviso) => {
    abrir([item, academia]);
    await carteira();
    await agir(await linha(item.nome), botao);
    expect(await screen.findByText(aviso)).toBeInTheDocument();
    expect(await carteira()).toHaveTextContent('Academia vence segunda-feira');
  });

  it('cancelar não muda nada', async () => {
    abrir([academia]);
    await userEvent.click(within(await carteira()).getByRole('button', { name: 'Paguei' }));
    await userEvent.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancelar' }),
    );
    expect(await carteira()).toHaveTextContent('Academia vence segunda-feira');
    expect(titulo()).not.toHaveFocus();
  });

  it('se a API recusa, o diálogo continua aberto com o erro, mesmo que a lista mude', async () => {
    const tela = abrir([fatura], {
      extras: {
        [ROTAS_CARTOES.pagar('k-1', MES)]: () => {
          tela.estado.vencimentos = [];
          return erroJson(422, 'O total da fatura mudou.');
        },
      },
    });
    await userEvent.click(within(await carteira()).getByRole('button', { name: 'Pagar fatura' }));
    const dialogo = screen.getByRole('dialog');
    await within(dialogo).findByRole('option', { name: 'Nubank' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Pagar fatura' }));
    await waitFor(async () =>
      expect(await carteira()).toHaveTextContent('Nenhuma conta para pagar'),
    );
    expect(screen.getByRole('dialog')).toHaveTextContent('O total da fatura mudou.');
  });
});

describe('fechar', () => {
  it('esconde pelo resto do dia, sem skeleton, e volta no dia seguinte', async () => {
    const primeira = abrir([academia]);
    await fechar();
    semCarteira();
    expect(titulo()).toHaveFocus();
    primeira.unmount();

    const segunda = abrir([academia]);
    await carregou();
    semCarteira();
    segunda.unmount();

    irPara('2026-12-26T15:00:00Z');
    abrir([academia]);
    expect(await carteira()).toHaveTextContent('Academia');
  });

  it('enquanto carrega, reserva o lugar do card só se ele não foi fechado hoje', async () => {
    const semResposta = () => new Promise<Response>(() => {}) as unknown as Response;
    const esqueleto = () => document.querySelector('.animate-pulse.h-20');
    const primeira = abrir([], { vencimentos: semResposta });
    expect(esqueleto()).toBeNull();
    await screen.findByRole('region', { name: 'Saldo atual' });
    expect(esqueleto()).toBeInTheDocument();
    primeira.unmount();

    localStorage.setItem(
      'contai.carteira-fechada.1',
      JSON.stringify({ dia: '2026-12-25', situacao: 'EM_DIA' }),
    );
    abrir([], { vencimentos: semResposta });
    await screen.findByRole('region', { name: 'Saldo atual' });
    expect(esqueleto()).toBeNull();
  });

  it('guarda só o dia e a situação', async () => {
    abrir([academia]);
    await fechar();
    expect(JSON.parse(localStorage.getItem('contai.carteira-fechada.1')!)).toEqual({
      dia: '2026-12-25',
      situacao: 'VENCENDO',
    });
  });

  it.each([
    ['mais urgente volta', [condominio], [academia, condominio], true],
    ['menos urgente não volta', [academia], [condominio], false],
    ['a mesma não volta', [academia], [academia, fatura], false],
  ])('%s', async (_, antes, depois, volta) => {
    const primeira = abrir(antes);
    await fechar();
    primeira.unmount();
    abrir(depois);
    await carregou();
    if (volta) await carteira();
    else semCarteira();
  });

  it('pagar pela lista não reabre', async () => {
    abrir([academia]);
    await fechar();
    await agir(await linha('Academia'), 'Paguei');
    expect(await screen.findByText('Academia: pagamento confirmado.')).toBeInTheDocument();
    semCarteira();
  });

  it('a que voltou por algo mais urgente mostra PAGA ao pagar por ela, e fecha de novo', async () => {
    const primeira = abrir([condominio]);
    await fechar();
    primeira.unmount();
    abrir([luz, condominio]);
    await agir(await carteira(), 'Paguei');
    expect(await carteira()).toHaveTextContent('Luz: pagamento confirmado.');
    await fechar();
    semCarteira();
  });

  it('o usuário A fecha, e o B continua vendo a dele', async () => {
    jaViuBoasVindas('2');
    const deA = abrir([academia]);
    await fechar();
    deA.unmount();
    abrir([academia], {
      extras: { [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ id: '2', nome: 'Bia' })) },
    });
    expect(await carteira()).toHaveTextContent('Academia');
  });
});

describe('boas-vindas', () => {
  beforeEach(() => localStorage.clear());

  it('aparece até sair do painel, e depois não volta', async () => {
    const primeira = abrir([condominio]);
    expect(await carteira()).toHaveTextContent('Olá, Ana. Falta 1 conta para fechar dezembro.');
    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(await carteira()).toHaveTextContent('Olá, Ana.');
    primeira.unmount();

    abrir([condominio]);
    expect(await carteira()).toHaveTextContent('Contas em dia.');
  });

  it('espera quando há algo mais urgente', async () => {
    const primeira = abrir([academia]);
    expect(await carteira()).toHaveTextContent('Academia vence');
    primeira.unmount();
    abrir([condominio]);
    expect(await carteira()).toHaveTextContent('Olá, Ana.');
  });
});

describe('localStorage com problema', () => {
  const recusar = () => {
    throw new DOMException('Bloqueado', 'SecurityError');
  };

  it('bloqueado: sem boas-vindas, e fechar vale mesmo saindo do painel e voltando', async () => {
    localStorage.clear();
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(recusar);
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(recusar);
    // Outro usuário: o que não foi salvo fica na memória até recarregar, e valeria para os outros testes
    abrir([condominio, aluguel], {
      extras: { [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ id: 'bloqueado' })) },
    });
    expect(await carteira()).toHaveTextContent('Contas em dia.');
    await fechar();
    semCarteira();
    await userEvent.click(screen.getAllByRole('link', { name: 'Contas' })[0]);
    await screen.findByRole('heading', { name: 'Contas', level: 1 });
    await userEvent.click(screen.getAllByRole('link', { name: 'Painel' })[0]);
    await carregou();
    semCarteira();
  });

  it.each([
    'nada disso',
    'null',
    '{"dia":"2026-12-25"}',
    '{"dia":"2026-12-25","situacao":"OUTRA"}',
  ])('valor inválido (%s) conta como não fechada', async (valor) => {
    localStorage.setItem('contai.carteira-fechada.1', valor);
    abrir([academia]);
    expect(await carteira()).toHaveTextContent('Academia');
  });
});
