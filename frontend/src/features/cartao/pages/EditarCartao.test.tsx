import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import { backendCartoes, cartaoFalso, contaFalsa } from '@/features/cartao/test/backendCartoes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const EDITAR = 'PUT /api/cartoes/k-1';
const AVISO = /as compras ainda não pagas podem mudar de fatura/;

const abrir = () => renderComApp(<App />, { rota: '/cartoes/k-1/editar' });
const salvar = async () =>
  userEvent.click(await screen.findByRole('button', { name: 'Salvar cartão' }));

describe('EditarCartao', () => {
  it('edita sem pedir valores iniciais, e sem aviso se as datas não mudam, mas com a prévia', async () => {
    const { corpos, buscasDeDatas } = backendCartoes({
      ativos: [cartaoFalso({ limite: '5000.00', limiteDisponivel: '4650.00' })],
      escritas: { [EDITAR]: () => Response.json(cartaoFalso()) },
    });
    abrir();

    const nome = await screen.findByLabelText('Nome do cartão');
    expect(nome).toHaveValue('Nubank');
    expect(screen.getByLabelText('Dia em que fecha')).toHaveValue('10');
    expect(screen.getByLabelText('Limite (opcional)')).toHaveValue('5000,00');
    expect(screen.queryByLabelText('Quanto já tem nessa fatura?')).not.toBeInTheDocument();
    expect(
      screen.queryByRole('button', { name: 'Adicionar compra parcelada' }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText(AVISO)).not.toBeInTheDocument();
    // A prévia aparece também na edição: as datas das regras atuais são buscadas uma vez
    expect(await screen.findByText(/Na fatura de janeiro de 2027: fecha em/)).toBeInTheDocument();

    await userEvent.type(nome, ' Ultravioleta');
    await userEvent.clear(screen.getByLabelText('Limite (opcional)'));
    await salvar();

    expect(await screen.findByRole('heading', { name: 'Cartões' })).toBeInTheDocument();
    expect(screen.getAllByText('Cartão Nubank Ultravioleta alterado.')).toHaveLength(1);
    expect(buscasDeDatas()).toHaveLength(1);
    expect(corpos[EDITAR]).toEqual({
      nome: 'Nubank Ultravioleta',
      fechamento: { tipo: 'DIA_FIXO', numero: 10 },
      vencimento: { tipo: 'DIA_FIXO', numero: 17 },
      contaId: 'c-1',
      limite: null,
    });
  });

  it('ao mudar as datas, avisa das compras e mostra como fica', async () => {
    const { corpos } = backendCartoes({
      ativos: [cartaoFalso()],
      escritas: { [EDITAR]: () => Response.json(cartaoFalso()) },
    });
    abrir();

    const vence = await screen.findByLabelText('Dia em que vence');
    await userEvent.clear(vence);
    await userEvent.type(vence, '18');

    expect(screen.getByText(AVISO)).toBeInTheDocument();
    expect(
      await screen.findByText(/Na fatura de janeiro de 2027: fecha em 11\/01\/2027 \(dia 10\)/),
    ).toBeInTheDocument();
    expect(screen.queryByLabelText('Quanto já tem nessa fatura?')).not.toBeInTheDocument();
    await salvar();

    await screen.findByRole('heading', { name: 'Cartões' });
    expect(corpos[EDITAR]).toMatchObject({ vencimento: { tipo: 'DIA_FIXO', numero: 18 } });
  });

  it('por dia útil, a prévia diz uma vez que sábado não conta', async () => {
    backendCartoes({
      ativos: [
        cartaoFalso({
          fechamento: { tipo: 'DIA_UTIL', numero: 5 },
          vencimento: { tipo: 'DIA_UTIL', numero: 10 },
        }),
      ],
    });
    abrir();
    expect(await screen.findAllByText('Sábado não conta como dia útil.')).toHaveLength(1);
  });

  it('mantém a conta atual mesmo arquivada', async () => {
    backendCartoes({
      contas: [contaFalsa({ id: 'c-2', nome: 'Itaú' })],
      ativos: [cartaoFalso({ conta: { id: 'c-velha', nome: 'Antiga', arquivada: true } })],
    });
    abrir();

    expect(await screen.findByLabelText('Conta que paga a fatura')).toHaveValue('c-velha');
    expect(screen.getByRole('option', { name: 'Antiga (arquivada)' })).toBeInTheDocument();
  });

  it('cartão que não existe ou foi arquivado', async () => {
    backendCartoes();
    abrir();

    expect(await screen.findByText(/Cartão não encontrado/)).toBeInTheDocument();
  });

  it('erro ao carregar mostra "Tentar de novo"', async () => {
    backendCartoes({ extras: { [ROTAS_CARTOES.cartoes]: () => erroJson(500, 'Fora do ar') } });
    abrir();

    expect(await screen.findByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
