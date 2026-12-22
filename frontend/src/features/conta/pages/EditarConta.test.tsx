import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { dadoFixo } from '@/test/dadoFixo';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', instituicao: 'Nubank' });

function backend(conta = nubank, put = () => Response.json(conta)) {
  return backendContas({
    contas: [conta],
    extratos: { [urlExtrato(conta.id, mesAtual())]: [] },
    extras: { [ROTAS_CONTAS.conta(conta.id)]: porMetodo({ PUT: put }) },
  });
}

const abrir = (contaId = 'c-1') => {
  renderComApp(<App />, { rota: `/contas/${contaId}/editar` });
  return screen.findByLabelText('Nome da conta');
};

describe('EditarConta', () => {
  it('abre preenchida, com o tipo só para leitura e sem campo de saldo', async () => {
    backend();
    expect(await abrir()).toHaveValue('Nubank');
    expect(dadoFixo('Tipo')).toHaveTextContent('Conta corrente');
    expect(screen.queryByLabelText('Tipo')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Instituição (opcional)')).toHaveValue('Nubank');
    expect(screen.queryByLabelText('Produto')).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/saldo/i)).not.toBeInTheDocument();
  });

  it('envia nome e instituição e volta para o extrato', async () => {
    const { corpos } = backend();
    const nome = await abrir();
    await userEvent.clear(nome);
    await userEvent.type(nome, 'Nubank PF');
    await userEvent.clear(screen.getByLabelText('Instituição (opcional)'));
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(screen.getAllByText('Conta Nubank PF alterada.')).toHaveLength(1);
    expect(corpos[ROTAS_CONTAS.conta('c-1')]).toEqual({
      nome: 'Nubank PF',
      instituicao: null,
      produto: null,
    });
  });

  it('investimento edita o produto', async () => {
    const tesouro = contaFalsa({
      id: 'c-3',
      nome: 'Tesouro',
      tipo: 'INVESTIMENTO',
      produto: 'Selic',
      instituicao: null,
    });
    const { corpos } = backend(tesouro);
    await abrir('c-3');
    const produto = screen.getByLabelText('Produto');
    expect(produto).toHaveValue('Selic');
    await userEvent.clear(produto);
    await userEvent.type(produto, 'IPCA+');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    await screen.findByRole('heading', { name: 'Tesouro' });
    expect(corpos[ROTAS_CONTAS.conta('c-3')]).toEqual({
      nome: 'Tesouro',
      instituicao: null,
      produto: 'IPCA+',
    });
  });

  it('valida o nome antes de enviar', async () => {
    const { corpos } = backend();
    await userEvent.clear(await abrir());
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByLabelText('Nome da conta')).toHaveAttribute('aria-invalid', 'true');
    expect(corpos[ROTAS_CONTAS.conta('c-1')]).toBeUndefined();
  });

  it('mostra o erro do backend', async () => {
    backend(nubank, () => erroJson(422, 'Conta arquivada não pode ser alterada.'));
    await abrir();
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Conta arquivada não pode ser alterada.',
    );
  });
});
