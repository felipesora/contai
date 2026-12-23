import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import {
  backendRecorrencias,
  categoriaFalsa,
  chamadas,
  contaFalsa,
  porMetodo,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { erroJson } from '@/test/backendFalso';
import { dadoFixo } from '@/test/dadoFixo';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank' });
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú' });
const moradia = categoriaFalsa({ id: 'cat-m', nome: 'Moradia' });

/** IPVA anual de janeiro, numa conta e numa categoria que foram arquivadas. */
const ipva = recorrenciaFalsa({
  id: 'r-ipva',
  nome: 'IPVA',
  valor: '-2345.67',
  frequencia: 'ANUAL',
  mesDoAno: 1,
  regra: { tipo: 'DIA_FIXO', numero: 15 },
  conta: { id: 'c-velha', nome: 'Conta antiga', arquivada: true },
  categoria: { id: 'cat-velha', nome: 'Carro' },
  inicio: '2027-01',
});

describe('EditarRecorrencia', () => {
  it('mantém conta e categoria arquivadas e não envia os campos fixos', async () => {
    const { corpos } = backendRecorrencias({
      contas: [nubank, itau],
      categorias: [moradia],
      ativas: [ipva],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencia('r-ipva')]: porMetodo({ PUT: () => Response.json(ipva) }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias/r-ipva/editar' });

    const nome = await screen.findByLabelText('Nome');
    expect(nome).toHaveValue('IPVA');
    expect(screen.getByLabelText('Valor')).toHaveValue('2345,67');
    expect(screen.getByLabelText('Conta')).toHaveValue('c-velha');
    expect(screen.getByRole('option', { name: 'Conta antiga (arquivada)' })).toBeInTheDocument();
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-velha');
    // "(arquivada)" só aparece com a lista de categorias carregada
    expect(await screen.findByRole('option', { name: 'Carro (arquivada)' })).toBeInTheDocument();
    expect(screen.getByLabelText('Dia do mês')).toHaveValue('15');

    for (const [rotulo, valor] of [
      ['Tipo', 'Despesa'],
      ['Frequência', 'Todo ano, em janeiro'],
      ['Início', 'janeiro de 2027'],
    ]) {
      expect(dadoFixo(rotulo)).toHaveTextContent(valor);
      expect(screen.queryByLabelText(rotulo)).not.toBeInTheDocument();
    }
    expect(screen.queryByRole('radio', { name: 'Receita' })).not.toBeInTheDocument();

    await userEvent.clear(nome);
    await userEvent.type(nome, 'IPVA do carro');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar recorrência' }));

    expect(await screen.findByRole('heading', { name: 'Recorrências' })).toBeInTheDocument();
    expect(screen.getAllByText('Recorrência IPVA do carro alterada.')).toHaveLength(1);
    expect(corpos[ROTAS_RECORRENCIAS.recorrencia('r-ipva')]).toEqual({
      nome: 'IPVA do carro',
      valor: '-2345.67',
      contaId: 'c-velha',
      categoriaId: 'cat-velha',
      regra: { tipo: 'DIA_FIXO', numero: 15 },
    });
  });

  it('troca a regra da data e a conta', async () => {
    const { corpos } = backendRecorrencias({
      contas: [nubank, itau],
      ativas: [recorrenciaFalsa()],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencia('r-1')]: porMetodo({
          PUT: () => Response.json(recorrenciaFalsa()),
        }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias/r-1/editar' });

    await userEvent.selectOptions(await screen.findByLabelText('Conta'), 'c-2');
    await userEvent.click(screen.getByRole('radio', { name: /dia útil/ }));
    await userEvent.clear(screen.getByLabelText('Qual dia útil'));
    await userEvent.type(screen.getByLabelText('Qual dia útil'), '5');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar recorrência' }));

    await screen.findByRole('heading', { name: 'Recorrências' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencia('r-1')]).toMatchObject({
      contaId: 'c-2',
      regra: { tipo: 'DIA_UTIL', numero: 5 },
    });
  });

  it('na edição não busca nem mostra a primeira data: o início não muda', async () => {
    const { fetchMock } = backendRecorrencias({ contas: [nubank], ativas: [ipva] });
    renderComApp(<App />, { rota: '/recorrencias/r-ipva/editar' });

    expect(await screen.findByLabelText('Nome')).toHaveValue('IPVA');
    await userEvent.clear(screen.getByLabelText('Dia do mês'));
    await userEvent.type(screen.getByLabelText('Dia do mês'), '20');

    expect(screen.queryByText(/A primeira/)).not.toBeInTheDocument();
    expect(chamadas(fetchMock).some((c) => c.includes('primeira-data'))).toBe(false);
  });

  it('recorrência que não está entre as ativas mostra "não encontrada"', async () => {
    backendRecorrencias({ contas: [nubank], ativas: [recorrenciaFalsa()] });
    renderComApp(<App />, { rota: '/recorrencias/outra/editar' });

    expect(
      await screen.findByText(
        'Recorrência não encontrada. Ela pode ter sido encerrada ou excluída.',
      ),
    ).toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo" quando a lista não carrega', async () => {
    backendRecorrencias({
      contas: [nubank],
      extras: { [ROTAS_RECORRENCIAS.recorrencias]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/recorrencias/r-1/editar' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar a recorrência',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  describe('recorrência antiga em conta de investimento', () => {
    const cdb = contaFalsa({ id: 'c-3', nome: 'CDB', tipo: 'INVESTIMENTO' });
    const antiga = recorrenciaFalsa({ conta: { id: 'c-3', nome: 'CDB', arquivada: false } });
    const abrir = (contas: (typeof cdb)[]) => {
      const backend = backendRecorrencias({ contas, ativas: [antiga] });
      renderComApp(<App />, { rota: '/recorrencias/r-1/editar' });
      return backend;
    };

    it('abre sem conta escolhida, explica e exige outra', async () => {
      const { corpos } = abrir([nubank, itau, cdb]);

      const conta = await screen.findByLabelText('Conta');
      expect(conta).toHaveValue('');
      expect(conta).toHaveAccessibleDescription(
        'A conta CDB é de investimento e não recebe receita nem despesa.',
      );
      expect(screen.queryByRole('option', { name: 'CDB' })).not.toBeInTheDocument();
      await userEvent.click(screen.getByRole('button', { name: 'Salvar recorrência' }));
      expect(await screen.findByText('Escolha a conta.')).toBeInTheDocument();
      expect(corpos).toEqual({});
    });

    it('com uma conta comum só, ela já vem escolhida', async () => {
      abrir([nubank, cdb]);
      expect(await screen.findByLabelText('Conta')).toHaveValue('c-1');
    });

    it('sem conta comum, mostra o convite no lugar do campo', async () => {
      abrir([cdb]);
      expect(await screen.findByRole('link', { name: 'Criar conta comum' })).toBeInTheDocument();
      expect(screen.queryByLabelText('Conta')).not.toBeInTheDocument();
    });
  });
});
