import { fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import { backendInvestimentos } from '@/features/investimento/test/backendInvestimentos';
import { hojeIso } from '@/lib/datas';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const nubank = contaFalsa({ dataReferencia: '2026-01-10', saldoAtual: '1000.00' });
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú', dataReferencia: '2026-01-10' });

const escrever = (rotulo: string, texto: string) =>
  userEvent.type(screen.getByLabelText(rotulo), texto);
const escolher = (rotulo: string) => userEvent.click(screen.getByRole('radio', { name: rotulo }));
const criar = () => userEvent.click(screen.getByRole('button', { name: 'Criar produto' }));
const mudarData = (data: string) =>
  fireEvent.change(screen.getByLabelText('Data da aplicação'), { target: { value: data } });

async function abrir() {
  renderComApp(<App />, { rota: '/investimentos/novo' });
  await screen.findByLabelText('Nome do produto');
}

async function abrirEmAplicarAgora() {
  await abrir();
  await escrever('Nome do produto', 'CDB 2028');
  await escrever('Tipo', 'CDB');
  await escolher('Não, vou aplicar agora');
}

describe('Novo produto já aplicado', () => {
  it('envia quanto aplicou e quanto vale, e abre o detalhe com o aviso', async () => {
    const { envios } = backendInvestimentos();
    await abrir();
    await escrever('Nome do produto', ' CDB 2028 ');
    await escrever('Tipo', 'CDB');
    await escrever('Instituição (opcional)', 'Nubank');
    expect(screen.getByLabelText('Quanto você aplicou até agora?')).toHaveAccessibleDescription(
      /Não mexe no saldo de nenhuma conta/,
    );
    await escrever('Quanto você aplicou até agora?', '2.000');
    await escrever('Quanto vale hoje? (opcional)', '2096,10');
    await criar();

    expect(await screen.findByRole('heading', { name: 'CDB 2028' })).toBeInTheDocument();
    expect(screen.getByText('Produto CDB 2028 criado.')).toBeInTheDocument();
    expect(envios).toEqual([
      {
        nome: 'CDB 2028',
        tipo: 'CDB',
        instituicao: 'Nubank',
        jaAplicado: { aplicado: '2000.00', valorHoje: '2096.10' },
      },
    ]);
  });

  it('sem o valor de hoje e sem instituição, vai null; zero é um valor', async () => {
    const { envios } = backendInvestimentos();
    await abrir();
    await escrever('Nome do produto', 'Cripto');
    await escrever('Tipo', 'Cripto');
    await escrever('Quanto você aplicou até agora?', '100');
    await criar();
    await screen.findByRole('heading', { name: 'CDB 2028' });
    expect(envios).toEqual([
      {
        nome: 'Cripto',
        tipo: 'Cripto',
        instituicao: null,
        jaAplicado: { aplicado: '100.00', valorHoje: null },
      },
    ]);
  });

  it('valor de hoje zero é enviado como zero', async () => {
    const { envios } = backendInvestimentos();
    await abrir();
    await escrever('Nome do produto', 'Cripto');
    await escrever('Tipo', 'Cripto');
    await escrever('Quanto você aplicou até agora?', '100');
    await escrever('Quanto vale hoje? (opcional)', '0');
    await criar();
    await screen.findByRole('heading', { name: 'CDB 2028' });
    expect(envios).toMatchObject([{ jaAplicado: { valorHoje: '0.00' } }]);
  });

  it('mostra todos os erros de uma vez e não envia', async () => {
    const { envios } = backendInvestimentos();
    await abrir();
    await criar();
    expect(await screen.findByText('Informe o nome do produto.')).toBeInTheDocument();
    expect(screen.getByText('Informe o tipo do produto.')).toBeInTheDocument();
    expect(screen.getByText('Informe o valor.')).toBeInTheDocument();
    expect(envios).toEqual([]);
  });

  it('sugere tipos, mas aceita qualquer texto', async () => {
    backendInvestimentos();
    await abrir();
    const lista = document.getElementById(screen.getByLabelText('Tipo').getAttribute('list')!)!;
    expect([...lista.querySelectorAll('option')].map((o) => o.value)).toContain('Tesouro');
  });
});

describe('Novo produto com aplicação agora', () => {
  it('envia a conta, o valor e a data, sem o bloco que ficou escondido', async () => {
    const { envios } = backendInvestimentos({ contas: [nubank, itau] });
    await abrir();
    // Um valor inválido no bloco escondido não pode prender o envio
    await escrever('Quanto você aplicou até agora?', 'abc');
    await escrever('Nome do produto', 'CDB 2028');
    await escrever('Tipo', 'CDB');
    await escolher('Não, vou aplicar agora');

    const conta = screen.getByLabelText('De qual conta sai o dinheiro?');
    expect(
      within(conta)
        .getAllByRole('option')
        .map((o) => o.textContent),
    ).toEqual(['Escolha a conta', 'Nubank', 'Itaú']);
    await userEvent.selectOptions(conta, 'Itaú');
    await escrever('Quanto vai aplicar?', '500');
    mudarData('2026-02-01');
    await criar();

    await screen.findByRole('heading', { name: 'CDB 2028' });
    expect(envios).toEqual([
      {
        nome: 'CDB 2028',
        tipo: 'CDB',
        instituicao: null,
        aplicacao: { contaId: 'c-2', valor: '500.00', data: '2026-02-01' },
      },
    ]);
  });

  it('com uma conta só, ela já vem escolhida, e a data é hoje', async () => {
    backendInvestimentos({ contas: [nubank] });
    await abrirEmAplicarAgora();
    expect(screen.getByLabelText('De qual conta sai o dinheiro?')).toHaveValue('c-1');
    expect(screen.getByLabelText('Data da aplicação')).toHaveValue(hojeIso());
  });

  it('no dia do saldo informado, pergunta se já tinha saído e envia a resposta', async () => {
    const { envios } = backendInvestimentos({ contas: [nubank] });
    await abrirEmAplicarAgora();
    expect(screen.queryByText(/já tinha saído do saldo/)).not.toBeInTheDocument();
    mudarData('2026-01-10');
    expect(
      screen.getByRole('group', { name: /já tinha saído do saldo de Nubank .* 10\/01\/2026/ }),
    ).toBeInTheDocument();
    await escrever('Quanto vai aplicar?', '500');
    await escolher('Sim');
    await criar();

    await screen.findByRole('heading', { name: 'CDB 2028' });
    expect(envios).toMatchObject([{ aplicacao: { incluidoNoSaldoDaConta: true } }]);
  });

  it('trocar a data desfaz a resposta', async () => {
    backendInvestimentos({ contas: [nubank] });
    await abrirEmAplicarAgora();
    mudarData('2026-01-10');
    await escolher('Sim');
    mudarData('2026-01-11');
    mudarData('2026-01-10');
    expect(screen.getByRole('radio', { name: 'Não' })).toBeChecked();
  });

  it('avisa quando a data é de antes do saldo informado e quando passa do saldo', async () => {
    backendInvestimentos({ contas: [nubank] });
    await abrirEmAplicarAgora();
    await escrever('Quanto vai aplicar?', '1500');
    expect(screen.getByRole('note')).toHaveTextContent('ela fica com -R$ 500,00');
    mudarData('2026-01-09');
    expect(screen.getByRole('note')).toHaveTextContent('é de antes do saldo que você informou');
  });

  it('sem conta, convida a criar uma e não deixa enviar', async () => {
    backendInvestimentos({ contas: [] });
    await abrirEmAplicarAgora();
    expect(screen.getByText(/precisa de uma conta de onde o dinheiro sai/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
    expect(screen.getByRole('button', { name: 'Criar produto' })).toBeDisabled();
    await escolher('Sim, já está aplicado');
    expect(screen.getByRole('button', { name: 'Criar produto' })).toBeEnabled();
  });

  it('mostra embaixo do campo o erro que vem da API', async () => {
    backendInvestimentos({
      contas: [nubank],
      aoCriar: () =>
        erroJson(400, 'Dados inválidos', [
          { campo: 'aplicacao.valor', mensagem: 'Valor recusado.' },
        ]),
    });
    await abrirEmAplicarAgora();
    await escrever('Quanto vai aplicar?', '500');
    await criar();
    expect(await screen.findByText('Valor recusado.')).toBeInTheDocument();
    expect(screen.getByLabelText('Quanto vai aplicar?')).toHaveAccessibleDescription(
      'Valor recusado.',
    );
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('erro sem campo aparece no topo, e o que foi digitado fica', async () => {
    backendInvestimentos({
      contas: [nubank],
      aoCriar: () => erroJson(422, 'A conta está arquivada.'),
    });
    await abrirEmAplicarAgora();
    await escrever('Quanto vai aplicar?', '500');
    await criar();
    expect(await screen.findByRole('alert')).toHaveTextContent('A conta está arquivada.');
    expect(screen.getByLabelText('Quanto vai aplicar?')).toHaveValue('500');

    await escrever('Quanto vai aplicar?', '0');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});

it('se as contas não carregam, deixa tentar de novo', async () => {
  backendInvestimentos({
    extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Erro interno') },
  });
  renderComApp(<App />, { rota: '/investimentos/novo' });
  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível carregar as contas');
});
