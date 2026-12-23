import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Previstos } from '@/features/recorrencia/api/previstos';
import { nomeDoMes } from '@/features/recorrencia/lib/descricoes';
import {
  backendRecorrencias,
  contaFalsa,
  previstoFalso,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { hojeIso } from '@/lib/datas';
import { formatarMes, mesAtual, somarMeses } from '@/lib/mes';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

type Rota = Parameters<typeof backendFalso>[0][string];

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const mesPassado = somarMeses(mes, -1);
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' });
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú', dataReferencia: '2020-01-01' });
const aluguel = recorrenciaFalsa({ id: 'r-1' });

/** Atrasado do mês passado, para confirmar com a data dele. */
const atrasado = previstoFalso({
  mesReferencia: mesPassado,
  situacao: 'ATRASADO',
  data: `${mesPassado}-10`,
});

const rota = (acao: string, mesReferencia = mesPassado, id = 'r-1') =>
  ROTAS_RECORRENCIAS.previsto(id, mesReferencia, acao);

/** O backend dos testes, com os previstos do mês atual mudando conforme a ação. */
function backendComPrevistos(
  inicial: Previstos,
  { contas = [nubank, itau], extras = {} as Record<string, Rota> } = {},
) {
  const estado = { previstos: inicial };
  const resultado = backendRecorrencias({
    contas,
    ativas: [aluguel],
    extras: {
      [ROTAS_RECORRENCIAS.previstos(mes)]: () => Response.json(estado.previstos),
      ...extras,
    },
  });
  return { ...resultado, estado };
}

const lista = (nome: string) => screen.findByRole('list', { name: nome });
const listaDoMes = () => lista(`Previstos de ${formatarMes(mes)}`);

/** Para onde vai o foco quando o botão usado sai da tela. */
const tituloDoMes = () => screen.getByRole('heading', { name: `Previstos de ${formatarMes(mes)}` });

async function abrirConfirmar(textoBotao = 'Paguei') {
  const atrasados = await lista('Atrasados');
  await userEvent.click(within(atrasados).getByRole('button', { name: textoBotao }));
  return screen.getByRole('dialog', { name: `${textoBotao}: Aluguel` });
}

describe('PrevistosDoMes', () => {
  it('atrasados de outro mês no topo, e cada situação com as ações certas', async () => {
    backendComPrevistos({
      atrasados: [atrasado],
      doMes: [
        previstoFalso({ recorrenciaId: 'r-p', nome: 'Internet', mesReferencia: mes }),
        previstoFalso({
          recorrenciaId: 'r-s',
          nome: 'Salário',
          tipo: 'RECEITA',
          valor: '4000.00',
          situacao: 'A_CONFIRMAR',
          mesReferencia: mes,
          categoria: { id: 'cat-t', nome: 'Trabalho' },
        }),
        previstoFalso({
          recorrenciaId: 'r-c',
          nome: 'Academia',
          situacao: 'CONFIRMADO',
          mesReferencia: mes,
          lancamentoId: 'l-1',
        }),
        previstoFalso({
          recorrenciaId: 'r-x',
          nome: 'Streaming',
          situacao: 'PULADO',
          mesReferencia: mes,
        }),
      ],
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const atrasados = await lista('Atrasados');
    const doMes = await listaDoMes();
    expect(within(atrasados).getByText('-R$ 1.500,00')).toHaveClass('text-erro');
    expect(within(doMes).getByText('+R$ 4.000,00')).toHaveClass('text-sucesso');
    // Atrasados vêm antes do mês
    expect(
      atrasados.compareDocumentPosition(doMes) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();

    const linha = (nome: string) =>
      within(doMes)
        .getAllByRole('listitem')
        .find((li) => within(li).queryByText(nome) !== null)!;
    const botoes = (li: HTMLElement) =>
      within(li)
        .queryAllByRole('button')
        .map((b) => b.textContent);

    expect(within(atrasados).getByText('Atrasado')).toBeInTheDocument();
    expect(botoes(within(atrasados).getByRole('listitem'))).toEqual([
      'Paguei',
      'Pular',
      'Ajustar data',
    ]);
    expect(within(atrasados).getByRole('listitem')).toHaveTextContent('-R$ 1.500,00');
    expect(within(atrasados).getByRole('listitem')).toHaveTextContent('Nubank · Sem categoria');

    expect(linha('Internet')).toHaveTextContent('Previsto');
    expect(botoes(linha('Internet'))).toEqual(['Paguei', 'Pular', 'Ajustar data']);
    expect(linha('Salário')).toHaveTextContent('Hoje');
    expect(linha('Salário')).toHaveTextContent('Trabalho');
    expect(botoes(linha('Salário'))).toEqual(['Recebi', 'Pular', 'Ajustar data']);
    expect(linha('Academia')).toHaveTextContent('Pago');
    expect(botoes(linha('Academia'))).toEqual([]);
    expect(linha('Streaming')).toHaveTextContent('Pulado');
    expect(botoes(linha('Streaming'))).toEqual(['Desfazer']);
  });

  it('no cartão, mostra o nome dele e não oferece confirmar numa conta', async () => {
    backendComPrevistos({
      atrasados: [],
      doMes: [
        previstoFalso({
          nome: 'Netflix',
          mesReferencia: mes,
          conta: null,
          cartao: { id: 'k-1', nome: 'Cartão Inter', arquivado: false },
        }),
      ],
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const doMes = within(await listaDoMes());
    expect(doMes.getByText(/Cartão Inter/)).toBeInTheDocument();
    expect(doMes.queryByRole('button', { name: 'Paguei' })).not.toBeInTheDocument();
    expect(doMes.getByRole('button', { name: 'Pular' })).toBeInTheDocument();
  });

  it('sem atrasados, a seção não aparece; sem nada no mês, diz "Nada previsto"', async () => {
    backendComPrevistos({ atrasados: [], doMes: [] });
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByText(`Nada previsto em ${formatarMes(mes)}.`)).toBeInTheDocument();
    expect(screen.queryByRole('list', { name: 'Atrasados' })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Atrasados' })).not.toBeInTheDocument();
  });

  it('confirma sem mudar nada: valor, data e conta do previsto', async () => {
    const { corpos } = backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      { extras: { [rota('confirmar')]: () => Response.json({}, { status: 201 }) } },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    expect(within(dialogo).getByLabelText('Valor')).toHaveValue('1500,00');
    expect(within(dialogo).getByLabelText('Data')).toHaveValue(`${mesPassado}-10`);
    expect(within(dialogo).getByLabelText('Conta')).toHaveValue('c-1');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota('confirmar')]).toEqual({
      valor: '-1500.00',
      data: `${mesPassado}-10`,
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
  });

  it('confirma corrigindo valor, data e conta', async () => {
    const { corpos } = backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      { extras: { [rota('confirmar')]: () => Response.json({}, { status: 201 }) } },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    const valor = within(dialogo).getByLabelText('Valor');
    await userEvent.clear(valor);
    await userEvent.type(valor, '1.620,50');
    const data = within(dialogo).getByLabelText('Data');
    await userEvent.clear(data);
    await userEvent.type(data, `${mesPassado}-12`);
    await screen.findByRole('option', { name: 'Itaú' });
    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-2');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota('confirmar')]).toEqual({
      valor: '-1620.50',
      data: `${mesPassado}-12`,
      contaId: 'c-2',
      incluidoNoSaldoInicial: false,
    });
  });

  it('confirmar um previsto que ainda não chegou sugere a data de hoje', async () => {
    backendComPrevistos({
      atrasados: [],
      doMes: [previstoFalso({ mesReferencia: mes, data: '2999-12-31', situacao: 'PREVISTO' })],
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Paguei' }));
    expect(
      within(screen.getByRole('dialog', { name: 'Paguei: Aluguel' })).getByLabelText('Data'),
    ).toHaveValue(hojeIso());
  });

  it('pergunta do saldo só no dia da data de referência da conta escolhida', async () => {
    const dia = `${mesPassado}-10`;
    const comReferencia = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: dia });
    const { corpos } = backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      {
        contas: [comReferencia, itau],
        extras: { [rota('confirmar')]: () => Response.json({}, { status: 201 }) },
      },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    const pergunta = await within(dialogo).findByRole('group', {
      name: /Esse valor já estava no saldo/,
    });
    // Outra conta, outra data de referência: a pergunta some
    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-2');
    expect(pergunta).not.toBeInTheDocument();
    // Data antes da referência: a pergunta de data anterior aparece no lugar
    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-1');
    const data = within(dialogo).getByLabelText('Data');
    await userEvent.clear(data);
    await userEvent.type(data, `${mesPassado}-09`);
    expect(
      within(dialogo).getByRole('group', { name: /Esse pagamento já tinha saído do saldo/ }),
    ).toBeInTheDocument();

    await userEvent.clear(data);
    await userEvent.type(data, dia);
    await userEvent.click(within(dialogo).getByRole('radio', { name: 'Sim' }));
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota('confirmar')]).toMatchObject({ incluidoNoSaldoInicial: true });
  });

  it('conta arquivada vem vazia e obriga a escolher outra', async () => {
    const { fetchMock } = backendComPrevistos({
      atrasados: [{ ...atrasado, conta: { id: 'c-velha', nome: 'Conta antiga', arquivada: true } }],
      doMes: [],
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    expect(within(dialogo).getByLabelText('Conta')).toHaveValue('');
    expect(dialogo).toHaveTextContent('A conta Conta antiga está arquivada. Escolha outra.');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    expect(await within(dialogo).findByText('Escolha a conta.')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/confirmar'))).toBe(false);
  });

  it('desativa o botão enquanto confirma', async () => {
    backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      { extras: { [rota('confirmar')]: () => new Promise<Response>(() => {}) } },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    expect(await within(dialogo).findByRole('button', { name: 'Aguarde…' })).toBeDisabled();
  });

  it('erro da API aparece dentro do diálogo', async () => {
    backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      { extras: { [rota('confirmar')]: () => erroJson(422, 'Este mês já foi confirmado.') } },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const dialogo = await abrirConfirmar();
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    expect(await within(dialogo).findByRole('alert')).toHaveTextContent(
      'Este mês já foi confirmado.',
    );
  });

  it('confirmar que leva o item para fora da tela avisa para qual mês ele foi', async () => {
    const { estado } = backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      {
        extras: {
          [rota('confirmar')]: () => {
            estado.previstos = { atrasados: [], doMes: [] };
            return Response.json({}, { status: 201 });
          },
        },
      },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await abrirConfirmar()).getByRole('button', { name: 'Paguei' }));

    expect(
      await screen.findByText(
        `Aluguel foi confirmado em 10/${mesPassado.slice(5)}/${mesPassado.slice(0, 4)} e aparece em ${formatarMes(mesPassado)}.`,
      ),
    ).toHaveAttribute('role', 'status');
    expect(tituloDoMes()).toHaveFocus();
    // Já está dito na tela: o aviso que some não repete
    expect(screen.queryByText('Aluguel: pagamento confirmado.')).not.toBeInTheDocument();
  });

  it('confirmar um item que continua na tela mostra o mesmo aviso do Painel', async () => {
    const pendente = previstoFalso({
      mesReferencia: mes,
      data: hojeIso(),
      situacao: 'A_CONFIRMAR',
    });
    const { estado } = backendComPrevistos(
      { atrasados: [], doMes: [pendente] },
      {
        extras: {
          [rota('confirmar', mes)]: () => {
            estado.previstos = { atrasados: [], doMes: [{ ...pendente, situacao: 'CONFIRMADO' }] };
            return Response.json({}, { status: 201 });
          },
        },
      },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Paguei' }));
    const dialogo = screen.getByRole('dialog', { name: 'Paguei: Aluguel' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    expect(await screen.findAllByText('Aluguel: pagamento confirmado.')).toHaveLength(1);
    expect(screen.queryByText(/foi confirmado em/)).not.toBeInTheDocument();
  });

  it('pular recusado mostra o erro na linha', async () => {
    const pendente = previstoFalso({ mesReferencia: mes, data: `${mes}-10` });
    backendComPrevistos(
      { atrasados: [], doMes: [pendente] },
      { extras: { [rota('pular', mes)]: () => erroJson(422, 'Este mês já foi confirmado.') } },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    const itens = within(await listaDoMes());
    await userEvent.click(itens.getByRole('button', { name: 'Pular' }));
    expect(await itens.findByRole('alert')).toHaveTextContent('Este mês já foi confirmado.');
    expect(itens.getByRole('button', { name: 'Pular' })).toBeEnabled();
  });

  it('pula e desfaz o pulo', async () => {
    const pendente = previstoFalso({ mesReferencia: mes, data: `${mes}-10` });
    const { estado, fetchMock } = backendComPrevistos(
      { atrasados: [], doMes: [pendente] },
      {
        extras: {
          [rota('pular', mes)]: () => {
            estado.previstos = { atrasados: [], doMes: [{ ...pendente, situacao: 'PULADO' }] };
            return new Response(null, { status: 204 });
          },
          [rota('desfazer-pulo', mes)]: () => {
            estado.previstos = { atrasados: [], doMes: [pendente] };
            return new Response(null, { status: 204 });
          },
        },
      },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Pular' }));
    const botaoDesfazer = await screen.findByRole('button', { name: 'Desfazer' });
    await waitFor(() => expect(tituloDoMes()).toHaveFocus());
    await userEvent.click(botaoDesfazer);
    expect(await screen.findByRole('button', { name: 'Pular' })).toBeInTheDocument();
    await waitFor(() => expect(tituloDoMes()).toHaveFocus());

    const chamadas = fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${String(url)}`);
    expect(chamadas).toContain(`POST ${rota('pular', mes)}`);
    expect(chamadas).toContain(`POST ${rota('desfazer-pulo', mes)}`);
  });

  it('ajusta a data e volta para a data da regra', async () => {
    const pendente = previstoFalso({ mesReferencia: mes, data: `${mes}-10` });
    const { estado, corpos } = backendComPrevistos(
      { atrasados: [], doMes: [pendente] },
      {
        extras: {
          [rota('data', mes)]: (init) => {
            const { data } = JSON.parse(String(init?.body));
            estado.previstos = {
              atrasados: [],
              doMes: [{ ...pendente, data: data ?? pendente.data, dataAjustada: data !== null }],
            };
            return new Response(null, { status: 204 });
          },
        },
      },
    );
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Ajustar data' }));
    let dialogo = screen.getByRole('dialog', { name: 'Ajustar data: Aluguel' });
    expect(
      within(dialogo).queryByRole('button', { name: 'Voltar para a data da regra' }),
    ).not.toBeInTheDocument();
    const data = within(dialogo).getByLabelText('Nova data');
    expect(data).toHaveValue(`${mes}-10`);
    await userEvent.clear(data);
    await userEvent.type(data, `${mes}-12`);
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Salvar data' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota('data', mes)]).toEqual({ data: `${mes}-12` });
    // Continua no mês: sem aviso
    expect(screen.queryByText(/agora cai em/)).not.toBeInTheDocument();

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Ajustar data' }));
    dialogo = screen.getByRole('dialog', { name: 'Ajustar data: Aluguel' });
    await userEvent.click(
      within(dialogo).getByRole('button', { name: 'Voltar para a data da regra' }),
    );

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota('data', mes)]).toEqual({ data: null });
  });

  it('ajuste para fora do período aceito mostra o erro antes de enviar', async () => {
    const pendente = previstoFalso({ mesReferencia: mes, data: `${mes}-10` });
    backendComPrevistos({ atrasados: [], doMes: [pendente] });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(within(await listaDoMes()).getByRole('button', { name: 'Ajustar data' }));
    const dialogo = screen.getByRole('dialog', { name: 'Ajustar data: Aluguel' });
    const data = within(dialogo).getByLabelText('Nova data');
    await userEvent.clear(data);
    await userEvent.type(data, `${somarMeses(mes, 2)}-15`);
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Salvar data' }));

    expect(
      await within(dialogo).findByText(
        'A data precisa ficar entre o mês anterior e o seguinte ao do previsto.',
      ),
    ).toBeInTheDocument();
  });

  it('dois itens da mesma recorrência no mesmo mês, com "referente a" no que é de outro mês', async () => {
    backendComPrevistos({
      atrasados: [],
      doMes: [
        previstoFalso({ mesReferencia: mesPassado, data: `${mes}-01` }),
        previstoFalso({ mesReferencia: mes, data: `${mes}-28` }),
      ],
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const itens = within(await listaDoMes()).getAllByRole('listitem');
    expect(itens).toHaveLength(2);
    const referente =
      mes.slice(0, 4) === mesPassado.slice(0, 4)
        ? `referente a ${nomeDoMes(Number(mesPassado.slice(5)))}`
        : `referente a ${nomeDoMes(Number(mesPassado.slice(5)))} de ${mesPassado.slice(0, 4)}`;
    expect(itens[0]).toHaveTextContent(referente);
    expect(itens[1]).not.toHaveTextContent('referente a');
  });

  it('mostra "Carregando" e erro com "Tentar de novo"', async () => {
    backendRecorrencias({
      contas: [nubank],
      ativas: [aluguel],
      extras: { [ROTAS_RECORRENCIAS.previstos(mes)]: () => new Promise<Response>(() => {}) },
    });
    const { unmount } = renderComApp(<App />, { rota: '/recorrencias' });
    expect(await screen.findByText('Carregando previstos…')).toBeInTheDocument();
    unmount();
    vi.restoreAllMocks();

    backendRecorrencias({
      contas: [nubank],
      ativas: [aluguel],
      extras: { [ROTAS_RECORRENCIAS.previstos(mes)]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/recorrencias' });
    const erro = await screen.findByRole('alert');
    expect(erro).toHaveTextContent('Não foi possível carregar os previstos');
    expect(within(erro).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});

describe('PrevistosDoMes: aviso de saldo', () => {
  it('"Paguei" avisa quando o valor passa do saldo, e acompanha o que é digitado', async () => {
    backendComPrevistos(
      { atrasados: [atrasado], doMes: [] },
      { contas: [{ ...nubank, saldoAtual: '1000.00' }] },
    );
    renderComApp(<App />, { rota: '/recorrencias' });
    const dialogo = within(await abrirConfirmar());

    expect(await dialogo.findByRole('note')).toHaveTextContent(
      /A conta Nubank tem R\$\s1\.000,00\. Depois disso, ela fica com -R\$\s500,00\./,
    );
    await userEvent.clear(dialogo.getByLabelText('Valor'));
    await userEvent.type(dialogo.getByLabelText('Valor'), '900');
    expect(dialogo.queryByRole('note')).not.toBeInTheDocument();
  });
});
