import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { Conta } from '@/api/contas';
import { ROTAS_CARTOES, ROTAS_CONTAS } from '@/api/rotas';
import type { Fatura } from '@/features/cartao/api/faturas';
import { cartaoFalso, contaFalsa, faturaFalsa } from '@/features/cartao/test/backendCartoes';
import { backendFatura, faturaCompleta, itemFalso } from '@/features/cartao/test/backendFatura';
import { hojeIso } from '@/lib/datas';
import { erroJson } from '@/test/backendFalso';
import { dadoFixo } from '@/test/dadoFixo';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const MES = '2020-06';
const PAGAR = `POST ${ROTAS_CARTOES.pagar('k-1', MES)}`;
// Fechou em 10/06/2020; a conta teve o saldo informado em 15/06/2020
const inter = contaFalsa({
  dataReferencia: '2020-06-15',
  saldoInformado: '1000.00',
  saldoAtual: '1000.00',
});
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú', dataReferencia: '2020-01-01' });
const cdb = contaFalsa({ id: 'c-3', nome: 'CDB', tipo: 'INVESTIMENTO' });

const fechada = (dados: Partial<Fatura> = {}) =>
  faturaCompleta({
    mesReferencia: MES,
    situacao: 'FECHADA',
    fechamento: '2020-06-10',
    vencimento: '2020-06-17',
    total: '-350.00',
    itens: [itemFalso()],
    ...dados,
  });

const pago = {
  situacao: 'PAGA' as const,
  pagamento: {
    lancamentoId: 'l-1',
    data: '2020-06-20',
    conta: { id: 'c-1', nome: 'Inter', arquivada: false },
  },
};

function backend({ contas = [inter, itau, cdb] as Conta[], recusa = '', fatura = fechada() } = {}) {
  return backendFatura({
    faturas: [fatura],
    extras: { [ROTAS_CONTAS.contas]: () => Response.json(contas) },
    escritas: {
      [PAGAR]: () => {
        if (recusa) {
          fatura.total = '-400.00';
          return erroJson(422, recusa);
        }
        Object.assign(fatura, pago);
        return Response.json({}, { status: 201 });
      },
    },
  });
}

async function abrirDialogo() {
  renderComApp(<App />, { rota: `/cartoes/k-1?fatura=${MES}` });
  await userEvent.click(await screen.findByRole('button', { name: 'Pagar fatura' }));
  const dialogo = within(screen.getByRole('dialog', { name: 'Pagar fatura: Nubank' }));
  await dialogo.findByRole('option', { name: 'Itaú' });
  return dialogo;
}

type Dialogo = Awaited<ReturnType<typeof abrirDialogo>>;
const mudarData = (dialogo: Dialogo, data: string) =>
  fireEvent.change(dialogo.getByLabelText('Data'), { target: { value: data } });
const confirmar = (dialogo: Dialogo) =>
  userEvent.click(dialogo.getByRole('button', { name: 'Pagar fatura' }));

describe('pagar a fatura', () => {
  it('com a conta que costuma pagar, hoje e o total só para leitura', async () => {
    const { corpos } = backend();
    const dialogo = await abrirDialogo();

    expect(dadoFixo('Valor')).toHaveTextContent('R$ 350,00');
    expect(dialogo.queryByLabelText('Valor')).not.toBeInTheDocument();
    expect(dialogo.getByText(/é o total da fatura e não muda aqui/)).toBeInTheDocument();
    // O navegador foca o primeiro elemento focável ao abrir o diálogo: precisa ser um que dá para usar
    expect(document.querySelector('dialog :is(input, select, button, a)')).toBe(
      dialogo.getByLabelText('Conta'),
    );
    expect(dialogo.getByLabelText('Conta')).toHaveValue('c-1');
    expect(dialogo.getByLabelText('Data')).toHaveValue(hojeIso());
    expect(dialogo.getByLabelText('Data')).toHaveAttribute('min', '2020-06-10');
    expect(dialogo.queryByRole('option', { name: 'CDB' })).not.toBeInTheDocument();
    expect(dialogo.getByText(/corrija as compras antes de pagar/)).toBeInTheDocument();
    await confirmar(dialogo);

    expect(await screen.findByText('Paga em 20/06/2020')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText('Fatura de junho de 2020 paga.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Pagar fatura' })).not.toBeInTheDocument();
    expect(corpos[PAGAR]).toEqual({
      total: '-350.00',
      data: hojeIso(),
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
  });

  it('com outra conta', async () => {
    const { corpos } = backend();
    const dialogo = await abrirDialogo();

    await userEvent.selectOptions(dialogo.getByLabelText('Conta'), 'c-2');
    await confirmar(dialogo);

    await waitFor(() => expect(corpos[PAGAR]).toMatchObject({ contaId: 'c-2' }));
  });

  it('antes do saldo informado pergunta; com "Sim", mantém a data e o saldo não muda', async () => {
    const { corpos } = backend();
    const dialogo = await abrirDialogo();

    mudarData(dialogo, '2020-06-12');
    expect(
      dialogo.getByRole('group', { name: /Esse pagamento já tinha saído do saldo/ }),
    ).toBeInTheDocument();
    await confirmar(dialogo);
    expect(
      await dialogo.findByText('Responda se esse valor já estava no saldo.'),
    ).toBeInTheDocument();
    expect(corpos).toEqual({});

    await userEvent.click(dialogo.getByRole('radio', { name: 'Sim' }));
    expect(dialogo.getByRole('note')).toHaveTextContent('O saldo da conta não muda.');
    await confirmar(dialogo);
    await waitFor(() => expect(corpos[PAGAR]).toMatchObject({ data: '2020-06-12' }));
  });

  it('com "Não", a data passa a ser hoje e diz quanto o saldo muda', async () => {
    const { corpos } = backend();
    const dialogo = await abrirDialogo();

    mudarData(dialogo, '2020-06-12');
    await userEvent.click(dialogo.getByRole('radio', { name: 'Não' }));
    expect(dialogo.getByLabelText('Em que dia você pagou?')).toHaveValue(hojeIso());
    expect(dialogo.getByRole('note')).toHaveTextContent(/O saldo da conta muda em R\$\s350,00/);
    await confirmar(dialogo);
    await waitFor(() =>
      expect(corpos[PAGAR]).toMatchObject({ data: hojeIso(), incluidoNoSaldoInicial: false }),
    );
  });

  it('saldo informado hoje: pergunta se o valor já estava nele', async () => {
    const { corpos } = backend({ contas: [{ ...inter, dataReferencia: hojeIso() }, itau] });
    const dialogo = await abrirDialogo();

    await userEvent.click(dialogo.getByRole('radio', { name: 'Sim' }));
    await confirmar(dialogo);
    await waitFor(() => expect(corpos[PAGAR]).toMatchObject({ incluidoNoSaldoInicial: true }));
  });

  it('recusa data antes do fechamento', async () => {
    const { corpos } = backend();
    const dialogo = await abrirDialogo();

    await userEvent.selectOptions(dialogo.getByLabelText('Conta'), 'c-2');
    mudarData(dialogo, '2020-06-09');
    await confirmar(dialogo);

    expect(
      await dialogo.findByText('O pagamento não pode ser antes do fechamento, em 10/06/2020.'),
    ).toBeInTheDocument();
    expect(corpos).toEqual({});
  });

  it('se o total mudou, mostra o motivo, recarrega, e o novo total vai no próximo envio', async () => {
    const recusa = 'O total da fatura mudou. Recarregue a página e confira antes de pagar.';
    const { corpos } = backend({ recusa });
    const dialogo = await abrirDialogo();

    await confirmar(dialogo);
    expect(await dialogo.findByText(recusa)).toBeInTheDocument();
    await waitFor(() => expect(dadoFixo('Valor')).toHaveTextContent('R$ 400,00'));

    await confirmar(dialogo);
    await waitFor(() => expect(corpos[PAGAR]).toMatchObject({ total: '-400.00' }));
  });

  it.each(['ABERTA', 'FUTURA', 'SEM_COBRANCA'] as const)('%s não se paga', async (situacao) => {
    backend({ fatura: fechada({ situacao }) });
    renderComApp(<App />, { rota: `/cartoes/k-1?fatura=${MES}` });

    expect(await screen.findByRole('button', { name: 'Ajustar datas' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Pagar fatura' })).not.toBeInTheDocument();
  });

  it('pela lista de cartões', async () => {
    const aPagar = faturaFalsa({
      mesReferencia: MES,
      fechamento: '2020-06-10',
      situacao: 'ATRASADA',
      total: '-350.00',
    });
    const cartao = cartaoFalso({ aPagar: [aPagar] });
    const { corpos } = backendFatura({
      cartao,
      escritas: {
        [PAGAR]: () => {
          cartao.aPagar = [];
          return Response.json({}, { status: 201 });
        },
      },
    });
    renderComApp(<App />, { rota: '/cartoes' });

    await userEvent.click(await screen.findByRole('button', { name: 'Pagar fatura' }));
    const dialogo = within(screen.getByRole('dialog'));
    await dialogo.findByRole('option', { name: 'Inter' });
    await confirmar(dialogo);

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[PAGAR]).toMatchObject({ total: '-350.00', contaId: 'c-1' });
    expect(screen.queryByRole('button', { name: 'Pagar fatura' })).not.toBeInTheDocument();
    expect(screen.getByText(/^Fatura de .* paga\.$/)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Seus cartões' })).toHaveFocus();
  });
});

describe('fatura vista de outros lugares', () => {
  it('aberta por Lançamentos, volta para lá com os filtros, mesmo depois das setas', async () => {
    backendFatura({ faturas: [fechada({ mesReferencia: '2020-05' }), fechada()] });
    const state = { voltarPara: 'lancamentos', parametros: 'categoria=cat-1&busca=feira' };
    renderComApp(<App />, {
      rota: { pathname: '/cartoes/k-1', search: `?fatura=${MES}`, state },
    });

    await userEvent.click(await screen.findByRole('button', { name: 'Fatura anterior' }));
    await screen.findByRole('heading', { name: 'Fatura de maio de 2020' });
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/lancamentos?categoria=cat-1&busca=feira',
    );
  });

  it('de cartão arquivado é só para consulta', async () => {
    const arquivado = cartaoFalso({ arquivado: true });
    backendFatura({
      faturas: [fechada({ situacao: 'SEM_COBRANCA' })],
      extras: {
        [ROTAS_CARTOES.cartoes]: () => Response.json([]),
        [ROTAS_CARTOES.arquivados]: () => Response.json([arquivado]),
      },
    });
    renderComApp(<App />, { rota: `/cartoes/k-1?fatura=${MES}` });

    expect(await screen.findByText(/Cartão arquivado: só para consulta/)).toBeInTheDocument();
    expect(await screen.findByRole('list', { name: 'Compras da fatura' })).toBeInTheDocument();
    for (const nome of ['Nova compra', 'Editar cartão', 'Editar Mercado']) {
      expect(screen.queryByRole('link', { name: nome })).not.toBeInTheDocument();
    }
    expect(screen.queryByRole('button', { name: 'Ajustar datas' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Excluir Mercado' })).not.toBeInTheDocument();
  });
});

describe('pagar a fatura: aviso de saldo', () => {
  const semSaldo = { ...inter, saldoAtual: '100.00' };

  it('fatura maior que o saldo avisa, segue a conta escolhida e não impede de pagar', async () => {
    const { corpos } = backend({ contas: [semSaldo, { ...itau, saldoAtual: '350.00' }] });
    const dialogo = await abrirDialogo();
    expect(dialogo.getByRole('note')).toHaveTextContent(
      /A conta Inter tem R\$\s100,00\. Depois disso, ela fica com -R\$\s250,00\./,
    );

    await userEvent.selectOptions(dialogo.getByLabelText('Conta'), 'c-2');
    expect(dialogo.queryByRole('note')).not.toBeInTheDocument();
    await userEvent.selectOptions(dialogo.getByLabelText('Conta'), 'c-1');
    await confirmar(dialogo);
    await waitFor(() => expect(corpos[PAGAR]).toMatchObject({ contaId: 'c-1' }));
  });

  it('não avisa se o pagamento já tinha saído do saldo', async () => {
    backend({ contas: [semSaldo, itau] });
    const dialogo = await abrirDialogo();
    mudarData(dialogo, '2020-06-12');
    await userEvent.click(dialogo.getByRole('radio', { name: 'Sim' }));
    expect(dialogo.getByRole('note')).toHaveTextContent('O saldo da conta não muda.');
  });

  it('no dia do saldo informado, segue a resposta', async () => {
    backend({ contas: [{ ...semSaldo, dataReferencia: hojeIso() }, itau] });
    const dialogo = await abrirDialogo();
    expect(dialogo.getByRole('note')).toBeInTheDocument();
    await userEvent.click(dialogo.getByRole('radio', { name: 'Sim' }));
    expect(dialogo.queryByRole('note')).not.toBeInTheDocument();
  });
});
