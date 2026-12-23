import { fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import { cartaoFalso } from '@/features/cartao/test/backendCartoes';
import {
  backendFatura,
  compraSalva,
  DESTINO_JANEIRO,
  faturaCompleta,
  itemFalso,
} from '@/features/cartao/test/backendFatura';
import { hojeIso } from '@/lib/datas';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const CRIAR = `POST ${ROTAS_CARTOES.compras('k-1')}`;
const EDITAR = `PUT ${ROTAS_CARTOES.compra('co-1')}`;
const VAI = 'Vai para a fatura de janeiro de 2027, que fecha em 11/01/2027 e vence em 18/01/2027.';

const abrirNova = () => renderComApp(<App />, { rota: '/cartoes/k-1/compras/nova' });
const abrirEdicao = () =>
  renderComApp(<App />, { rota: '/cartoes/k-1/compras/co-1/editar?fatura=2027-01' });
const naFatura = (mes = 'janeiro de 2027') =>
  screen.findByRole('heading', { name: `Fatura de ${mes}` });
const salvar = (nome = 'Salvar') => userEvent.click(screen.getByRole('button', { name: nome }));

const mudarData = (data: string) =>
  fireEvent.change(screen.getByLabelText('Data'), { target: { value: data } });

async function trocar(rotulo: string, texto: string) {
  const campo = await screen.findByLabelText(rotulo);
  await userEvent.clear(campo);
  await userEvent.type(campo, texto);
}

describe('NovaCompra', () => {
  it('à vista: valor negativo, hoje, sem mesFatura, e abre a fatura em que caiu', async () => {
    const { corpos } = backendFatura({ escritas: { [CRIAR]: () => compraSalva() } });
    abrirNova();

    await trocar('Valor total da compra', '1.234,56');
    expect(await screen.findByText(VAI)).toBeInTheDocument();
    await screen.findByRole('option', { name: 'Casa' });
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'cat-1');
    await trocar('Descrição (opcional)', 'Mercado');
    await salvar();

    await naFatura();
    expect(screen.getAllByText('Compra salva na fatura de janeiro de 2027.')).toHaveLength(1);
    expect(corpos[CRIAR]).toEqual({
      tipo: 'COMPRA',
      valor: '-1234.56',
      parcelas: 1,
      data: hojeIso(),
      descricao: 'Mercado',
      categoriaId: 'cat-1',
    });
  });

  it('parcelada: mostra quanto é cada parcela e envia o total', async () => {
    const { corpos } = backendFatura({ escritas: { [CRIAR]: () => compraSalva() } });
    abrirNova();

    await trocar('Valor total da compra', '100');
    await trocar('Em quantas parcelas', '3');
    expect(screen.getByText(/1 de R\$\s33,34 e 2 de R\$\s33,33/)).toBeInTheDocument();
    expect(await screen.findByText(/A primeira parcela vai para a fatura/)).toBeInTheDocument();
    await salvar();

    await naFatura();
    expect(
      screen.getAllByText('Compra salva. A primeira parcela está na fatura de janeiro de 2027.'),
    ).toHaveLength(1);
    expect(corpos[CRIAR]).toMatchObject({ valor: '-100.00', parcelas: 3 });
  });

  it('estorno: valor positivo, sem parcelas', async () => {
    const { corpos } = backendFatura({ escritas: { [CRIAR]: () => compraSalva() } });
    abrirNova();

    await trocar('Em quantas parcelas', '3');
    await userEvent.click(screen.getByRole('radio', { name: 'Estorno' }));
    expect(screen.queryByLabelText('Em quantas parcelas')).not.toBeInTheDocument();
    expect(screen.queryByText(/A compra foi de/)).not.toBeInTheDocument();
    await trocar('Valor do estorno', '50');
    await salvar();

    await naFatura();
    expect(screen.getAllByText('Estorno salvo na fatura de janeiro de 2027.')).toHaveLength(1);
    expect(corpos[CRIAR]).toMatchObject({ tipo: 'ESTORNO', valor: '50.00', parcelas: 1 });
  });

  it('"Registrar estorno" abre com a descrição e a categoria da compra', async () => {
    const item = itemFalso({ categoria: { id: 'cat-2', nome: 'Lazer' } });
    const { corpos } = backendFatura({
      faturas: [faturaCompleta({ itens: [item] })],
      escritas: { [CRIAR]: () => compraSalva() },
    });
    renderComApp(<App />, { rota: '/cartoes/k-1' });

    await userEvent.click(
      await screen.findByRole('link', { name: 'Registrar estorno de Mercado' }),
    );
    expect(await screen.findByLabelText('Descrição (opcional)')).toHaveValue('Mercado');
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-2');
    expect(screen.getByLabelText('Valor do estorno')).toHaveValue('');
    expect(screen.getByText(/^A compra foi de R\$\s100,00\.$/)).toBeInTheDocument();
    await trocar('Valor do estorno', '40');
    await salvar();

    await naFatura();
    expect(corpos[CRIAR]).toMatchObject({
      tipo: 'ESTORNO',
      valor: '40.00',
      descricao: 'Mercado',
      categoriaId: 'cat-2',
    });
  });

  it('"Registrar estorno" de uma parcelada diz o total e as parcelas', async () => {
    const item = itemFalso({
      valor: '-966.68',
      valorDaCompra: '-2900.00',
      parcela: 1,
      parcelas: 3,
    });
    backendFatura({ faturas: [faturaCompleta({ itens: [item] })] });
    renderComApp(<App />, { rota: '/cartoes/k-1' });

    await userEvent.click(
      await screen.findByRole('link', { name: 'Registrar estorno de Mercado' }),
    );
    expect(
      await screen.findByText(/^A compra foi de R\$\s2\.900,00, em 3 parcelas\.$/),
    ).toBeInTheDocument();
  });

  it('"Registrar estorno" de uma em andamento diz quanto faltava', async () => {
    const item = itemFalso({ valorDaCompra: '-400.00', parcelas: 4, parcelasAnteriores: 6 });
    backendFatura({ faturas: [faturaCompleta({ itens: [item] })] });
    renderComApp(<App />, { rota: '/cartoes/k-1' });

    expect(await screen.findByText(/7.de.10/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('link', { name: 'Registrar estorno de Mercado' }));
    expect(await screen.findByText(/^Faltavam R\$\s400,00, em 4 parcelas\.$/)).toBeInTheDocument();
  });

  it('trocar a data muda a sugerida e desfaz a escolha; escolher outra envia mesFatura', async () => {
    const [dezembro] = DESTINO_JANEIRO.opcoes;
    const { corpos } = backendFatura({
      destinos: { '2026-12-01': { sugerida: dezembro, opcoes: DESTINO_JANEIRO.opcoes } },
      escritas: { [CRIAR]: () => compraSalva('2027-02') },
      faturas: [faturaCompleta(), faturaCompleta({ mesReferencia: '2027-02' })],
    });
    abrirNova();

    await trocar('Valor total da compra', '100');
    await userEvent.click(await screen.findByRole('button', { name: 'Escolher outra fatura' }));
    await userEvent.selectOptions(screen.getByLabelText('Fatura'), '2026-12');
    expect(screen.getByText(/Vai para a fatura de dezembro de 2026/)).toBeInTheDocument();

    mudarData('2026-12-02');
    expect(await screen.findByText(VAI)).toBeInTheDocument();
    mudarData('2026-12-01');
    expect(await screen.findByText(/Vai para a fatura de dezembro de 2026/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Escolher outra fatura' }));
    await userEvent.selectOptions(screen.getByLabelText('Fatura'), '2027-02');
    await salvar();

    await naFatura('fevereiro de 2027');
    expect(corpos[CRIAR]).toMatchObject({ data: '2026-12-01', mesFatura: '2027-02' });
  });

  it('se a fatura da data já foi paga, obriga a escolher outra', async () => {
    const [dezembro, janeiro] = DESTINO_JANEIRO.opcoes;
    const { corpos } = backendFatura({
      destinos: { [hojeIso()]: { sugerida: dezembro, opcoes: [janeiro] } },
      escritas: { [CRIAR]: () => compraSalva() },
    });
    abrirNova();

    await trocar('Valor total da compra', '100');
    expect(await screen.findByText(/que não recebe mais compras. Escolha outra/)).toBeVisible();
    await salvar();
    expect(await screen.findAllByText('Escolha a fatura.')).toHaveLength(1);
    expect(corpos).toEqual({});

    await userEvent.selectOptions(screen.getByLabelText('Fatura'), '2027-01');
    await salvar();
    await naFatura();
    expect(corpos[CRIAR]).toMatchObject({ mesFatura: '2027-01' });
  });

  it('erro ao buscar a fatura não impede de salvar; erro da API aparece no formulário', async () => {
    backendFatura({
      escritas: { [CRIAR]: () => erroJson(422, 'Recusado pela API.') },
      extras: {
        [ROTAS_CARTOES.faturaDaCompra('k-1', hojeIso())]: () => erroJson(500, 'Fora do ar'),
      },
    });
    abrirNova();

    await trocar('Valor total da compra', '100');
    expect(await screen.findByText(/Não foi possível buscar a fatura/)).toBeInTheDocument();
    await salvar();

    expect(await screen.findByText('Recusado pela API.')).toBeInTheDocument();
    expect(screen.getByLabelText('Valor total da compra')).toHaveValue('100');
  });

  it('valida o valor e as parcelas antes de enviar', async () => {
    const { corpos } = backendFatura();
    abrirNova();

    await trocar('Em quantas parcelas', '49');
    await salvar();

    expect(await screen.findByText('Informe o valor.')).toBeInTheDocument();
    expect(corpos).toEqual({});

    await trocar('Valor total da compra', '100');
    expect(await screen.findByText('Informe de 1 a 48 parcelas.')).toBeInTheDocument();
  });
});

describe('EditarCompra', () => {
  it('mostra o valor total e, sem mexer na fatura, não envia mesFatura', async () => {
    const item = itemFalso({ parcela: 1, parcelas: 3, valorDaCompra: '-300.00' });
    const { corpos } = backendFatura({
      faturas: [faturaCompleta({ itens: [item] })],
      escritas: { [EDITAR]: () => compraSalva('2027-01', '2027-03') },
    });
    abrirEdicao();

    expect(await screen.findByLabelText('Valor total da compra')).toHaveValue('300,00');
    await trocar('Descrição (opcional)', 'Feira');
    await salvar('Salvar alterações');

    await naFatura();
    expect(screen.getAllByText('Compra alterada.')).toHaveLength(1);
    expect(corpos[EDITAR]).toEqual({
      valor: '-300.00',
      parcelas: 3,
      data: '2026-12-15',
      descricao: 'Feira',
      categoriaId: null,
    });
  });

  it('cadastrada em andamento: avisa que o valor é só do que faltava', async () => {
    const item = itemFalso({ parcelas: 4, parcelasAnteriores: 6, valorDaCompra: '-400.00' });
    backendFatura({ faturas: [faturaCompleta({ itens: [item] })] });
    abrirEdicao();
    expect(
      await screen.findByText(/cadastrada em andamento: .* As 6 anteriores não contam aqui\.$/),
    ).toBeInTheDocument();
  });

  it('mantém a fatura escolhida, mesmo longe da data, até a data mudar', async () => {
    const item = itemFalso({ faturaEscolhida: true, primeiraFatura: '2027-05' });
    const { corpos } = backendFatura({
      faturas: [faturaCompleta({ itens: [item] }), faturaCompleta({ mesReferencia: '2027-05' })],
      escritas: { [EDITAR]: () => compraSalva('2027-05') },
    });
    abrirEdicao();

    expect(await screen.findByText('Continua na fatura de maio de 2027.')).toBeInTheDocument();
    mudarData('2026-12-14');
    expect(await screen.findByText(VAI)).toBeInTheDocument();
    mudarData('2026-12-15');
    expect(await screen.findByText('Continua na fatura de maio de 2027.')).toBeInTheDocument();
    await salvar('Salvar alterações');

    // A compra saiu da fatura de onde a edição foi aberta: abre a dela
    await naFatura('maio de 2027');
    expect(corpos[EDITAR]).toMatchObject({ data: '2026-12-15', mesFatura: '2027-05' });
  });

  it('mudar a data de uma compra com fatura escolhida não envia a escolha antiga', async () => {
    const item = itemFalso({ faturaEscolhida: true });
    const { corpos } = backendFatura({
      faturas: [faturaCompleta({ itens: [item] })],
      escritas: { [EDITAR]: () => compraSalva() },
    });
    abrirEdicao();

    await screen.findByLabelText('Data');
    mudarData('2026-12-14');
    await salvar('Salvar alterações');

    await naFatura();
    expect(corpos[EDITAR]).not.toHaveProperty('mesFatura');
  });

  it('editar um estorno avisa que o estorno foi alterado', async () => {
    const item = itemFalso({ tipo: 'ESTORNO', valor: '50.00', valorDaCompra: '50.00' });
    backendFatura({
      faturas: [faturaCompleta({ itens: [item] })],
      escritas: { [EDITAR]: () => compraSalva() },
    });
    abrirEdicao();

    await trocar('Descrição (opcional)', 'Devolução');
    await salvar('Salvar alterações');

    await naFatura();
    expect(screen.getAllByText('Estorno alterado.')).toHaveLength(1);
  });

  it('compra que não está na fatura da URL', async () => {
    backendFatura();
    abrirEdicao();

    await waitFor(() => expect(screen.getByText(/Compra não encontrada/)).toBeInTheDocument());
  });
});

describe('compra: aviso de limite', () => {
  const cartao = cartaoFalso({ limite: '1000.00', limiteDisponivel: '600.00' });

  it('compara o valor total, e não a parcela, e não impede de salvar', async () => {
    const { corpos } = backendFatura({ cartao, escritas: { [CRIAR]: () => compraSalva() } });
    abrirNova();
    await trocar('Valor total da compra', '1000');
    await trocar('Em quantas parcelas', '10');
    expect(screen.getByRole('note')).toHaveTextContent(
      /Essa compra passa do limite disponível em R\$\s400,00\./,
    );
    await salvar();
    await naFatura();
    expect(corpos[CRIAR]).toMatchObject({ valor: '-1000.00' });
  });

  it('não avisa em estorno', async () => {
    backendFatura({ cartao });
    abrirNova();
    await trocar('Valor total da compra', '1000');
    await userEvent.click(screen.getByRole('radio', { name: 'Estorno' }));
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('cartão sem limite', async () => {
    backendFatura();
    abrirNova();
    await trocar('Valor total da compra', '1000');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('na edição, desconta o valor antigo', async () => {
    const item = itemFalso({ valorDaCompra: '-400.00' });
    backendFatura({ cartao, faturas: [faturaCompleta({ itens: [item] })] });
    abrirEdicao();
    await trocar('Valor total da compra', '1000');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await trocar('Valor total da compra', '1050');
    expect(screen.getByRole('note')).toHaveTextContent(
      /Com essa mudança, a compra passa do limite disponível em R\$\s50,00\./,
    );
  });
});
