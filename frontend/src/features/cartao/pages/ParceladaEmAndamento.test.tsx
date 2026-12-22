import { act, screen } from '@testing-library/react';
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
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

const CRIAR = `POST ${ROTAS_CARTOES.compras('k-1')}`;
const DESTINO = ROTAS_CARTOES.faturaDaCompra('k-1', hojeIso());
const PERGUNTA = 'A parcela da fatura de janeiro de 2027 já está no app?';
const [DEZEMBRO, JANEIRO, FEVEREIRO] = DESTINO_JANEIRO.opcoes;

const FATURAS = [faturaCompleta(), faturaCompleta({ mesReferencia: '2027-02' })];
const abrir = () => renderComApp(<App />, { rota: '/cartoes/k-1/compras/em-andamento' });
const digitar = async (rotulo: string, texto: string) =>
  userEvent.type(await screen.findByLabelText(rotulo), texto);
const botaoSalvar = () => screen.getByRole('button', { name: 'Salvar' });
const salvar = () => userEvent.click(botaoSalvar());
const naFatura = (mes: string) => screen.findByRole('heading', { name: `Fatura de ${mes}` });

describe('ParceladaEmAndamento', () => {
  it('a da fatura atual já está no app: começa na próxima', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      escritas: { [CRIAR]: () => compraSalva('2027-02', '2027-05') },
    });
    abrir();

    await digitar('Descrição (opcional)', 'Geladeira');
    await digitar('Valor da parcela', '100');
    expect(await screen.findByRole('group', { name: PERGUNTA })).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'Sim' })).toBeChecked();
    expect(screen.getByText('Não conte a de janeiro.')).toBeInTheDocument();
    await digitar('Quantas parcelas faltam', '4');
    await screen.findByRole('option', { name: 'Casa' });
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'cat-1');
    expect(
      screen.getByText(
        /^4 parcelas de R\$\s100,00, nas faturas de fevereiro a maio de 2027\. Total: R\$\s400,00\.$/,
      ),
    ).toBeInTheDocument();
    await salvar();

    await naFatura('fevereiro de 2027');
    expect(
      screen.getAllByText('Compra salva. A primeira parcela está na fatura de fevereiro de 2027.'),
    ).toHaveLength(1);
    expect(corpos[CRIAR]).toEqual({
      tipo: 'COMPRA',
      valor: '-400.00',
      parcelas: 4,
      data: hojeIso(),
      descricao: 'Geladeira',
      categoriaId: 'cat-1',
      mesFatura: '2027-02',
    });
  });

  it('ainda não está: a dica, o resumo e a fatura enviada passam para a atual', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      escritas: { [CRIAR]: () => compraSalva('2027-01', '2027-05') },
    });
    abrir();

    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '5');
    await userEvent.click(await screen.findByRole('radio', { name: 'Não' }));
    expect(screen.getByText('Conte a de janeiro.')).toBeInTheDocument();
    expect(screen.getByText(/nas faturas de janeiro a maio de 2027/)).toBeInTheDocument();
    await salvar();

    await naFatura('janeiro de 2027');
    expect(corpos[CRIAR]).toMatchObject({
      valor: '-500.00',
      parcelas: 5,
      data: hojeIso(),
      mesFatura: '2027-01',
    });
  });

  it('virada de ano e uma parcela só', async () => {
    backendFatura({
      destinos: { [hojeIso()]: { sugerida: DEZEMBRO, opcoes: [DEZEMBRO, JANEIRO] } },
    });
    abrir();

    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '1');
    expect(
      await screen.findByText(/^1 parcela de R\$\s100,00, na fatura de janeiro de 2027\.$/),
    ).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    await digitar('Quantas parcelas faltam', '2');
    expect(
      screen.getByText(/nas faturas de dezembro de 2026 a novembro de 2027/),
    ).toBeInTheDocument();
  });

  it('se a atual não recebe compras, não pergunta e começa na próxima', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      destinos: { [hojeIso()]: { sugerida: JANEIRO, opcoes: [FEVEREIRO] } },
      escritas: { [CRIAR]: () => compraSalva('2027-02') },
    });
    abrir();

    expect(await screen.findByText(/As parcelas começam na de fevereiro de 2027/)).toBeVisible();
    expect(screen.queryByRole('radio')).not.toBeInTheDocument();
    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '2');
    await salvar();

    await naFatura('fevereiro de 2027');
    expect(corpos[CRIAR]).toMatchObject({ mesFatura: '2027-02' });
  });

  it('se nem a próxima recebe compras, avisa e não deixa salvar', async () => {
    backendFatura({ destinos: { [hojeIso()]: { sugerida: JANEIRO, opcoes: [] } } });
    abrir();

    expect(
      await screen.findByText(/A fatura de fevereiro de 2027 não recebe mais compras/),
    ).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();
  });

  it('sem saber a fatura não salva; "Tentar de novo" busca outra vez', async () => {
    let responder: (resposta: Response) => void = () => {};
    let buscas = 0;
    const { corpos } = backendFatura({
      extras: {
        [DESTINO]: () => {
          buscas += 1;
          if (buscas === 1) return new Promise<Response>((resolve) => (responder = resolve));
          return Response.json(DESTINO_JANEIRO);
        },
      },
    });
    abrir();

    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '4{Enter}');
    expect(screen.getByText('Buscando a fatura atual…')).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();

    responder(erroJson(500, 'Fora do ar'));
    expect(await screen.findByText(/Não foi possível buscar a fatura atual/)).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();
    expect(corpos).toEqual({});

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await screen.findByRole('group', { name: PERGUNTA })).toBeInTheDocument();
    expect(botaoSalvar()).toBeEnabled();
    expect(screen.getByLabelText('Valor da parcela')).toHaveValue('100');
  });

  it('valida antes de enviar', async () => {
    const { corpos } = backendFatura();
    abrir();

    await digitar('Quantas parcelas faltam', '49');
    await screen.findByRole('group', { name: PERGUNTA });
    await salvar();
    expect(await screen.findByText('Informe o valor.')).toBeInTheDocument();
    expect(screen.getByText('Informe de 1 a 48 parcelas.')).toBeInTheDocument();
    expect(corpos).toEqual({});
  });

  it('erro do backend aparece sem perder o que foi digitado', async () => {
    backendFatura({ escritas: { [CRIAR]: () => erroJson(422, 'Recusado pela API.') } });
    abrir();

    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '4');
    await screen.findByRole('group', { name: PERGUNTA });
    await salvar();

    expect(await screen.findByText('Recusado pela API.')).toBeInTheDocument();
    expect(screen.getByLabelText('Valor da parcela')).toHaveValue('100');
    expect(screen.getByLabelText('Quantas parcelas faltam')).toHaveValue('4');
  });

  it('o aviso de limite usa o total, e esconde os números com os valores ocultos', async () => {
    backendFatura({ cartao: cartaoFalso({ limite: '1000.00', limiteDisponivel: '300.00' }) });
    abrir();

    await digitar('Valor da parcela', '100');
    await digitar('Quantas parcelas faltam', '4');
    expect(screen.getByRole('note')).toHaveTextContent(
      /Essa compra passa do limite disponível em R\$\s100,00\./,
    );
    act(() => ocultarValores(true));
    expect(screen.getByRole('note')).toHaveTextContent(
      /^Essa compra passa do limite disponível\.$/,
    );
    expect(await screen.findByText(/^4 parcelas de R\$ ••••,/)).toBeInTheDocument();
  });
});

describe('link em Nova compra', () => {
  const LINK = { name: 'Cadastre só o que falta.' };

  it('leva para a parcelada em andamento', async () => {
    backendFatura();
    renderComApp(<App />, { rota: '/cartoes/k-1/compras/nova' });
    await userEvent.click(await screen.findByRole('link', LINK));
    expect(
      await screen.findByRole('heading', { name: 'Compra parcelada em andamento' }),
    ).toBeInTheDocument();
  });

  it('não aparece ao registrar um estorno', async () => {
    backendFatura({ faturas: [faturaCompleta({ itens: [itemFalso()] })] });
    renderComApp(<App />, { rota: '/cartoes/k-1' });
    await userEvent.click(
      await screen.findByRole('link', { name: 'Registrar estorno de Mercado' }),
    );
    await screen.findByLabelText('Valor do estorno');
    expect(screen.queryByRole('link', LINK)).not.toBeInTheDocument();
  });
});
