import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import { cartaoFalso } from '@/features/cartao/test/backendCartoes';
import {
  backendFatura,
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

const CRIAR = `POST ${ROTAS_CARTOES.comprasEmAndamento('k-1')}`;
const DESTINO = ROTAS_CARTOES.faturaDaCompra('k-1', hojeIso());
const pergunta = (parcela: string) => `A ${parcela}, da fatura de janeiro de 2027, já está no app?`;
const criada = (primeiraFatura: string, parcelas: number, parcelasAnteriores: number) =>
  Response.json({
    id: 'co-1',
    primeiraFatura,
    ultimaFatura: primeiraFatura,
    parcelas,
    parcelasAnteriores,
  });
const [DEZEMBRO, JANEIRO, FEVEREIRO] = DESTINO_JANEIRO.opcoes;

const FATURAS = [faturaCompleta(), faturaCompleta({ mesReferencia: '2027-02' })];
const abrir = () => renderComApp(<App />, { rota: '/cartoes/k-1/compras/em-andamento' });
/** Troca o que está no campo: "Quantas você já pagou" começa com 0. */
const digitar = async (rotulo: string, texto: string) => {
  const campo = await screen.findByLabelText(rotulo);
  await userEvent.clear(campo);
  await userEvent.type(campo, texto);
};
const preencher = async (total: string, vezes: string, pagas?: string) => {
  await digitar('Valor total da compra', total);
  await digitar('Em quantas vezes', vezes);
  if (pagas) await digitar('Quantas você já pagou', pagas);
};
const botaoSalvar = () => screen.getByRole('button', { name: 'Salvar' });
const salvar = () => userEvent.click(botaoSalvar());
const naFatura = (mes: string) => screen.findByRole('heading', { name: `Fatura de ${mes}` });

describe('ParceladaEmAndamento', () => {
  it('o violão: a 1ª ainda não está no app, e as 3 são criadas de uma vez', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      escritas: { [CRIAR]: () => criada('2027-01', 3, 0) },
    });
    abrir();

    await digitar('Descrição (opcional)', 'Violão');
    expect(screen.getByLabelText('Quantas você já pagou')).toHaveValue('0');
    await preencher('600', '3');
    await userEvent.click(
      within(await screen.findByRole('group', { name: pergunta('1ª parcela') })).getByRole(
        'radio',
        { name: 'Não' },
      ),
    );
    await screen.findByRole('option', { name: 'Casa' });
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'cat-1');
    expect(
      screen.getByText(
        /^Cada parcela: R\$\s200,00\. O app vai criar 3 parcelas, nas faturas de janeiro a março de 2027\. Total: R\$\s600,00\.$/,
      ),
    ).toBeInTheDocument();
    await salvar();

    await naFatura('janeiro de 2027');
    expect(
      screen.getAllByText(
        'Compra salva. A parcela 1\u00a0de\u00a03 está na fatura de janeiro de 2027.',
        {
          normalizer: (texto) => texto,
        },
      ),
    ).toHaveLength(1);
    expect(corpos[CRIAR]).toEqual({
      descricao: 'Violão',
      valorTotal: '-600.00',
      parcelas: 3,
      pagas: 0,
      faturaAtualIncluida: false,
      faturaAtual: '2027-01',
      categoriaId: 'cat-1',
    });
  });

  it('a geladeira: a da fatura atual já está no app, e começa na próxima', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      escritas: { [CRIAR]: () => criada('2027-02', 4, 6) },
    });
    abrir();

    expect(await screen.findByRole('group', { name: pergunta('parcela') })).toBeInTheDocument();
    expect(
      screen.getByText('Conte só as de antes da fatura de janeiro de 2027.'),
    ).toBeInTheDocument();
    await preencher('1000', '10', '5');
    // O número acompanha o que foi digitado
    expect(screen.getByRole('group', { name: pergunta('6ª parcela') })).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'Sim' })).toBeChecked();
    expect(
      screen.getByText(/O app vai criar 4 parcelas, nas faturas de fevereiro a maio de 2027/),
    ).toBeInTheDocument();
    await salvar();

    await naFatura('fevereiro de 2027');
    expect(screen.getByText(/A parcela 7.de.10 está na fatura de fevereiro/)).toBeInTheDocument();
    expect(corpos[CRIAR]).toMatchObject({ parcelas: 10, pagas: 5, faturaAtualIncluida: true });
  });

  it('virada de ano, uma parcela só e a sobra dos centavos', async () => {
    backendFatura({
      destinos: { [hojeIso()]: { sugerida: DEZEMBRO, opcoes: [DEZEMBRO, JANEIRO] } },
    });
    abrir();

    await preencher('300', '3', '1');
    expect(
      await screen.findByText(
        /^Cada parcela: R\$\s100,00\. O app vai criar 1 parcela, na fatura de janeiro de 2027\.$/,
      ),
    ).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    await preencher('100', '3', '0');
    expect(
      screen.getByText(
        /^1ª parcela: R\$\s33,34\. As outras: R\$\s33,33\. .* de dezembro de 2026 a fevereiro de 2027/,
      ),
    ).toBeInTheDocument();
  });

  it('não falta nenhuma: explica e não deixa salvar', async () => {
    backendFatura();
    abrir();

    await preencher('300', '3', '2');
    expect(
      await screen.findByText('Não falta nenhuma parcela: a última já está na fatura de janeiro.'),
    ).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();
    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    expect(botaoSalvar()).toBeEnabled();
  });

  it('se a atual não recebe compras, não pergunta e começa na próxima', async () => {
    const { corpos } = backendFatura({
      faturas: FATURAS,
      destinos: { [hojeIso()]: { sugerida: JANEIRO, opcoes: [FEVEREIRO] } },
      escritas: { [CRIAR]: () => criada('2027-02', 2, 1) },
    });
    abrir();

    expect(await screen.findByText(/As parcelas começam na de fevereiro de 2027/)).toBeVisible();
    expect(screen.queryByRole('radio')).not.toBeInTheDocument();
    await preencher('600', '3');
    await salvar();

    await naFatura('fevereiro de 2027');
    expect(corpos[CRIAR]).toMatchObject({ faturaAtualIncluida: true, faturaAtual: '2027-01' });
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

    await preencher('400', '4{Enter}');
    expect(screen.getByText('Buscando a fatura atual…')).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();

    responder(erroJson(500, 'Fora do ar'));
    expect(await screen.findByText(/Não foi possível buscar a fatura atual/)).toBeInTheDocument();
    expect(botaoSalvar()).toBeDisabled();
    expect(corpos).toEqual({});

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await screen.findByRole('group', { name: pergunta('1ª parcela') })).toBeInTheDocument();
    expect(botaoSalvar()).toBeEnabled();
    expect(screen.getByLabelText('Valor total da compra')).toHaveValue('400');
  });

  it('valida antes de enviar', async () => {
    const { corpos } = backendFatura();
    abrir();

    await digitar('Em quantas vezes', '49');
    await screen.findByRole('group', { name: pergunta('parcela') });
    await salvar();
    expect(await screen.findByText('Informe o valor.')).toBeInTheDocument();
    expect(screen.getByText('Informe de 2 a 48 vezes.')).toBeInTheDocument();
    expect(corpos).toEqual({});
  });

  it('se a fatura fechou com a tela aberta, mostra o erro e busca a atual de novo', async () => {
    let fechou = false;
    const { corpos } = backendFatura({
      extras: {
        [DESTINO]: () =>
          Response.json(fechou ? { sugerida: FEVEREIRO, opcoes: [FEVEREIRO] } : DESTINO_JANEIRO),
      },
      escritas: {
        [CRIAR]: () => {
          fechou = true;
          return erroJson(422, 'A fatura atual agora é a de 02/2027.');
        },
      },
    });
    abrir();

    await preencher('400', '4');
    await screen.findByRole('group', { name: pergunta('1ª parcela') });
    await salvar();

    expect(await screen.findByText('A fatura atual agora é a de 02/2027.')).toBeInTheDocument();
    expect(
      await screen.findByText('Conte só as de antes da fatura de fevereiro de 2027.'),
    ).toBeInTheDocument();
    expect(screen.getByLabelText('Valor total da compra')).toHaveValue('400');
    expect(screen.getByLabelText('Em quantas vezes')).toHaveValue('4');
    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    await salvar();
    expect(corpos[CRIAR]).toMatchObject({ faturaAtual: '2027-02' });
  });

  it('o aviso de limite usa o que falta, e esconde os números com os valores ocultos', async () => {
    backendFatura({ cartao: cartaoFalso({ limite: '1000.00', limiteDisponivel: '300.00' }) });
    abrir();

    await preencher('500', '5');
    expect(await screen.findByRole('note')).toHaveTextContent(
      /Essa compra passa do limite disponível em R\$\s100,00\./,
    );
    act(() => ocultarValores(true));
    expect(screen.getByRole('note')).toHaveTextContent(
      /^Essa compra passa do limite disponível\.$/,
    );
    expect(screen.getByText(/^Cada parcela: R\$ ••••\. .* Total: R\$ ••••\.$/)).toBeInTheDocument();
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
