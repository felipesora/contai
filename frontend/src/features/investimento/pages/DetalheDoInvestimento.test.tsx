import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import type { InvestimentoDetalhado } from '@/features/investimento/api/investimentos';
import {
  aplicacaoFalsa,
  backendDoProduto,
  itemFalso,
  produtoFalso,
} from '@/features/investimento/test/backendInvestimentos';
import { hojeIso } from '@/lib/datas';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

const nubank = contaFalsa({ dataReferencia: '2026-01-10', saldoAtual: '3740.00' });

/** Vale 2.096,10, informado em 20/12; aplicou 500 em 10/12 e 1.500 já estavam aplicados. */
const detalhe = (dados: Partial<InvestimentoDetalhado> = {}): InvestimentoDetalhado => ({
  ...produtoFalso({ aplicadoInicial: '1500.00' }),
  historico: [itemFalso(), aplicacaoFalsa()],
  ...dados,
});

async function abrir(opcoes: Parameters<typeof backendDoProduto>[0]) {
  const backend = backendDoProduto({ contas: [nubank], ...opcoes });
  renderComApp(<App />, { rota: '/investimentos/p-1' });
  await screen.findByRole('heading', { name: 'Histórico' });
  return backend;
}

const clicar = (nome: string | RegExp) =>
  userEvent.click(screen.getByRole('button', { name: nome }));
const dialogo = () => screen.getByRole('dialog');
const confirmar = (nome: string) =>
  userEvent.click(within(dialogo()).getByRole('button', { name: nome }));
const escrever = (rotulo: string, texto: string) =>
  userEvent.type(within(dialogo()).getByLabelText(rotulo), texto);
const mudarData = (data: string) =>
  fireEvent.change(within(dialogo()).getByLabelText('Data'), { target: { value: data } });
const linha = (texto: string) => screen.getByText(texto).closest('li')!;
const resumo = () => screen.getByRole('region', { name: 'Resumo do produto' });
const semDialogo = () =>
  waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

describe('Detalhe', () => {
  it('mostra os números e as ações', async () => {
    await abrir({ produto: detalhe() });
    expect(resumo()).toHaveTextContent('R$ 2.096,10');
    expect(resumo()).toHaveTextContent('AplicadoR$ 2.000,00');
    expect(resumo()).toHaveTextContent('ResgatadoR$ 0,00');
    expect(resumo()).toHaveTextContent('+R$ 96,10 (4,8%)');
    for (const nome of [
      'Aplicar',
      'Resgatar',
      'Editar',
      'Arquivar',
      'Excluir',
      'Atualizar valor',
    ]) {
      expect(screen.getByRole('button', { name: nome })).toBeInTheDocument();
    }
    expect(screen.queryByText(/está zerado/)).not.toBeInTheDocument();
  });

  it('zerado depois de aplicar sugere arquivar; sem nenhuma aplicação, não', async () => {
    await abrir({ produto: detalhe({ valorAtual: '0.00' }) });
    expect(screen.getByText(/Este produto está zerado/)).toBeInTheDocument();
  });

  it('nunca usado não sugere arquivar e diz que não há movimentação', async () => {
    await abrir({
      produto: detalhe({
        valorAtual: '0.00',
        aplicado: '0.00',
        aplicadoInicial: '0.00',
        historico: [],
      }),
    });
    expect(screen.queryByText(/está zerado/)).not.toBeInTheDocument();
    expect(screen.getByText('Nenhuma movimentação ainda.')).toBeInTheDocument();
    expect(screen.queryByText('Já estava aplicado')).not.toBeInTheDocument();
  });

  it('arquivado não tem ações, só desarquivar', async () => {
    const { escritas } = await abrir({
      produto: detalhe({ arquivado: true }),
      depois: detalhe(),
    });
    expect(
      screen.queryByRole('button', { name: /^(Editar|Excluir|Aplicar|Resgatar|Atua)/ }),
    ).toBeNull();

    await clicar('Desarquivar');
    expect(await screen.findByRole('button', { name: 'Aplicar' })).toBeInTheDocument();
    expect(screen.getByText('Produto CDB 2028 desarquivado.')).toBeInTheDocument();
    expect(escritas).toMatchObject([
      { metodo: 'POST', rota: '/api/investimentos/p-1/desarquivar' },
    ]);
  });
});

describe('Histórico', () => {
  it('mostra cada tipo de item, inclusive os antigos', async () => {
    await abrir({
      produto: detalhe({
        historico: [
          itemFalso({ id: 'v-3', data: '2026-12-20', variacao: '63.35' }),
          itemFalso({ id: 'v-2', data: '2026-12-19', valor: '6000.00', variacao: '0.00' }),
          aplicacaoFalsa({ descricao: 'Décimo terceiro' }),
          aplicacaoFalsa({ id: 'l-2', transferenciaId: 't-2', tipo: 'RESGATE', valor: '800.00' }),
          itemFalso({
            id: 'l-3',
            tipo: 'RECEITA',
            valor: '7.00',
            variacao: null,
            descricao: 'Juros',
          }),
          itemFalso({
            id: 'l-4',
            tipo: 'DESPESA',
            valor: '3.00',
            variacao: null,
            descricao: 'Taxa',
          }),
        ],
      }),
    });
    expect(screen.getAllByText('Valor atualizado')).toHaveLength(2);
    expect(screen.getByText('+R$ 63,35').closest('li')).toHaveTextContent(
      '+R$ 63,35 desde a informação anteriorR$ 2.096,10',
    );
    expect(linha('Sem mudança')).toHaveTextContent('R$ 6.000,00');
    expect(linha('Aplicação')).toHaveTextContent('Saiu de Nubank · Décimo terceiro+R$ 500,00');
    expect(linha('Resgate')).toHaveTextContent('Entrou em Nubank-R$ 800,00');
    expect(linha('Receita')).toHaveTextContent('Juros+R$ 7,00');
    expect(linha('Despesa')).toHaveTextContent('Taxa-R$ 3,00');
    expect(linha('Já estava aplicado')).toHaveTextContent('R$ 1.500,00');
    // Receita e despesa antigas só se excluem
    expect(within(linha('Receita')).queryByRole('button', { name: /Editar/ })).toBeNull();
    expect(within(linha('Receita')).getByRole('button', { name: /Excluir/ })).toBeInTheDocument();
    expect(within(linha('Já estava aplicado')).queryByRole('button')).toBeNull();
  });

  it('item com a outra conta arquivada não tem ações', async () => {
    await abrir({
      produto: detalhe({
        historico: [aplicacaoFalsa({ conta: { id: 'c-9', nome: 'Antiga', arquivada: true } })],
      }),
    });
    expect(within(linha('Aplicação')).queryByRole('button')).toBeNull();
  });

  it('editar uma aplicação envia a descrição gravada e atualiza os números', async () => {
    const { escritas } = await abrir({
      produto: detalhe({ historico: [aplicacaoFalsa({ descricao: 'Bônus' })] }),
      depois: detalhe({ aplicado: '2100.00' }),
    });
    await clicar('Editar Aplicação de 10/12/2026');
    expect(within(dialogo()).getByLabelText('Valor')).toHaveValue('500,00');
    expect(dialogo()).toHaveTextContent('Saiu deNubank');
    await userEvent.clear(within(dialogo()).getByLabelText('Valor'));
    await escrever('Valor', '600');
    await confirmar('Salvar');

    await semDialogo();
    expect(resumo()).toHaveTextContent('AplicadoR$ 2.100,00');
    expect(screen.getByText('Aplicação alterada.')).toBeInTheDocument();
    expect(escritas).toEqual([
      {
        metodo: 'PUT',
        rota: '/api/investimentos/p-1/movimentacoes/t-1',
        corpo: { valor: '600.00', data: '2026-12-10', descricao: 'Bônus' },
      },
    ]);
  });

  it('a descrição pode ser trocada e apagada', async () => {
    const { escritas } = await abrir({
      produto: detalhe({ historico: [aplicacaoFalsa({ descricao: 'Bônus' })] }),
    });
    await clicar('Editar Aplicação de 10/12/2026');
    const descricao = within(dialogo()).getByLabelText('Descrição (opcional)');
    expect(descricao).toHaveValue('Bônus');
    await userEvent.clear(descricao);
    await confirmar('Salvar');
    await semDialogo();
    expect(escritas).toMatchObject([{ corpo: { descricao: null } }]);
  });

  describe('no dia do saldo informado', () => {
    const conta = { ...nubank, dataReferencia: '2026-12-10' };
    const editar = async (incluidoNoSaldoDaConta: boolean) => {
      const backend = await abrir({
        produto: detalhe({ historico: [aplicacaoFalsa({ incluidoNoSaldoDaConta })] }),
        contas: [conta],
      });
      await clicar('Editar Aplicação de 10/12/2026');
      return backend;
    };
    const resposta = (nome: string) => within(dialogo()).getByRole('radio', { name: nome });

    it('mostra a resposta gravada e, sem mudança, não a reenvia', async () => {
      const { escritas } = await editar(true);
      expect(within(dialogo()).getByText(/já tinha saído/)).toBeInTheDocument();
      expect(resposta('Sim')).toBeChecked();
      await confirmar('Salvar');
      await semDialogo();
      expect(escritas[0].corpo).not.toHaveProperty('incluidoNoSaldoDaConta');
    });

    it.each([
      [true, 'Não', false],
      [false, 'Sim', true],
    ])('gravada %s, trocar para %s envia a correção', async (gravada, nome, enviada) => {
      const { escritas } = await editar(gravada);
      await userEvent.click(resposta(nome));
      await confirmar('Salvar');
      await semDialogo();
      expect(escritas[0].corpo).toMatchObject({ incluidoNoSaldoDaConta: enviada });
    });

    it('ir para outra data e voltar traz a resposta gravada', async () => {
      await editar(true);
      mudarData('2026-12-11');
      expect(within(dialogo()).queryByText(/já tinha saído/)).toBeNull();
      mudarData('2026-12-10');
      expect(resposta('Sim')).toBeChecked();
    });

    it('trocar de "Sim" para "Não" tira o valor do saldo, e o aviso conta com isso', async () => {
      await abrir({
        produto: detalhe({ historico: [aplicacaoFalsa({ incluidoNoSaldoDaConta: true })] }),
        contas: [{ ...conta, saldoAtual: '100.00' }],
      });
      await clicar('Editar Aplicação de 10/12/2026');
      expect(within(dialogo()).queryByText(/fica com/)).toBeNull();
      await userEvent.click(resposta('Não'));
      expect(within(dialogo()).getByText(/fica com -R\$\s400,00/)).toBeInTheDocument();
    });
  });

  it('o diálogo de excluir diz de qual produto e de qual conta', async () => {
    await abrir({ produto: detalhe() });
    await clicar('Excluir Aplicação de 10/12/2026');
    expect(dialogo()).toHaveTextContent('A aplicação sai de CDB 2028 e da conta Nubank');
  });

  it('ao mudar a data para o dia do saldo informado, pergunta e envia a resposta', async () => {
    const conta = { ...nubank, dataReferencia: '2026-12-11' };
    const { escritas } = await abrir({ produto: detalhe(), contas: [conta] });
    await clicar('Editar Aplicação de 10/12/2026');
    mudarData('2026-12-11');
    await userEvent.click(within(dialogo()).getByRole('radio', { name: 'Sim' }));
    await confirmar('Salvar');
    await semDialogo();
    expect(escritas[0].corpo).toMatchObject({ data: '2026-12-11', incluidoNoSaldoDaConta: true });
    // A linha foi para outro dia, e o botão que abriu o diálogo saiu da tela
    expect(screen.getByRole('heading', { name: 'Histórico' })).toHaveFocus();
  });

  it('editar um valor informado', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Editar Valor atualizado de 20/12/2026');
    await userEvent.clear(within(dialogo()).getByLabelText('Valor'));
    await escrever('Valor', '0');
    await confirmar('Salvar');
    await semDialogo();
    expect(escritas).toEqual([
      {
        metodo: 'PUT',
        rota: '/api/investimentos/p-1/valores/v-1',
        corpo: { valor: '0.00', data: '2026-12-20' },
      },
    ]);
  });

  it.each([
    { botao: 'Excluir Aplicação de 10/12/2026', rota: '/api/investimentos/p-1/movimentacoes/t-1' },
    { botao: 'Excluir Valor atualizado de 20/12/2026', rota: '/api/investimentos/p-1/valores/v-1' },
    { botao: 'Excluir Receita de 01/12/2026', rota: '/api/lancamentos/l-3' },
  ])('$botao atualiza os números e leva o foco ao título', async ({ botao, rota }) => {
    const receita = itemFalso({ id: 'l-3', tipo: 'RECEITA', data: '2026-12-01', variacao: null });
    const { escritas } = await abrir({
      produto: detalhe({ historico: [itemFalso(), aplicacaoFalsa(), receita] }),
      depois: detalhe({ valorAtual: '1234.00', historico: [] }),
    });
    await clicar(botao);
    await confirmar('Excluir');
    await semDialogo();
    expect(resumo()).toHaveTextContent('R$ 1.234,00');
    expect(screen.getByRole('heading', { name: 'Histórico' })).toHaveFocus();
    expect(escritas).toEqual([{ metodo: 'DELETE', rota, corpo: undefined }]);
  });

  it('a recusa de excluir aparece no diálogo aberto', async () => {
    await abrir({
      produto: detalhe(),
      recusa: () => erroJson(422, 'Com essa mudança o produto ficaria com valor negativo.'),
    });
    await clicar('Excluir Aplicação de 10/12/2026');
    await confirmar('Excluir');
    expect(await within(dialogo()).findByRole('alert')).toHaveTextContent('valor negativo');
  });
});

describe('Aplicar', () => {
  it('mostra como a conta fica e envia', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Aplicar');
    expect(within(dialogo()).queryByRole('note')).toBeNull();
    await escrever('Valor', '500');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent(
      'Nubank: R$ 3.740,00 → R$ 3.240,00. Não conta como despesa.',
    );
    await confirmar('Aplicar');
    await semDialogo();
    expect(screen.getByText('Aplicação registrada.')).toBeInTheDocument();
    expect(escritas).toEqual([
      {
        metodo: 'POST',
        rota: '/api/investimentos/p-1/aplicacoes',
        corpo: { contaId: 'c-1', valor: '500.00', data: hojeIso() },
      },
    ]);
  });

  it('avisa quando passa do saldo, sem mostrar a mesma conta duas vezes', async () => {
    await abrir({ produto: detalhe() });
    await clicar('Aplicar');
    await escrever('Valor', '4000');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('ela fica com -R$ 260,00');
  });

  it('no dia do saldo informado, quem já tinha saído não muda o saldo', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Aplicar');
    await escrever('Valor', '500');
    mudarData('2026-01-10');
    await userEvent.click(within(dialogo()).getByRole('radio', { name: 'Sim' }));
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('Nubank não muda');
    await confirmar('Aplicar');
    await semDialogo();
    expect(escritas[0].corpo).toMatchObject({ incluidoNoSaldoDaConta: true });
  });

  it('antes do saldo informado, avisa que ele não muda', async () => {
    await abrir({ produto: detalhe() });
    await clicar('Aplicar');
    mudarData('2026-01-09');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('é de antes do saldo');
  });

  it('a recusa aparece no diálogo aberto, com o que foi digitado', async () => {
    await abrir({
      produto: detalhe(),
      recusa: () => erroJson(422, 'Este produto foi cadastrado com a data de 01/12/2026.'),
    });
    await clicar('Aplicar');
    await escrever('Valor', '500');
    await confirmar('Aplicar');
    expect(await within(dialogo()).findByRole('alert')).toHaveTextContent(
      'foi cadastrado com a data',
    );
    expect(within(dialogo()).getByLabelText('Valor')).toHaveValue('500');
  });

  it('com mais de uma conta, pede a escolha', async () => {
    const { escritas } = await abrir({
      produto: detalhe(),
      contas: [nubank, contaFalsa({ id: 'c-2', nome: 'Itaú' })],
    });
    await clicar('Aplicar');
    const opcoes = within(dialogo()).getAllByRole('option');
    expect(opcoes.map((o) => o.textContent)).toEqual(['Escolha a conta', 'Nubank', 'Itaú']);
    await escrever('Valor', '500');
    await confirmar('Aplicar');
    expect(await within(dialogo()).findByText('Escolha a conta.')).toBeInTheDocument();
    expect(escritas).toEqual([]);
  });

  it('sem conta comum, leva a criar uma', async () => {
    await abrir({ produto: detalhe(), contas: [] });
    await clicar('Aplicar');
    expect(within(dialogo()).getByRole('link', { name: 'Criar conta comum' })).toBeInTheDocument();
  });

  it('a prévia some enquanto salva', async () => {
    const { fetchMock } = await abrir({ produto: detalhe() });
    await clicar('Aplicar');
    await escrever('Valor', '500');
    fetchMock.mockImplementation(() => new Promise(() => {}));
    await confirmar('Aplicar');
    await waitFor(() => expect(within(dialogo()).queryByRole('note')).toBeNull());
  });
});

describe('Resgatar', () => {
  it('parcial mostra quanto o produto passa a valer', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Resgatar');
    await escrever('Quanto caiu na conta?', '96,10');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent(
      'O produto passa a valer R$ 2.000,00. O rendimento não muda.',
    );
    await confirmar('Resgatar');
    await semDialogo();
    expect(screen.getByText('Resgate registrado.')).toBeInTheDocument();
    expect(escritas).toEqual([
      {
        metodo: 'POST',
        rota: '/api/investimentos/p-1/resgates',
        corpo: { contaId: 'c-1', valor: '96.10', data: hojeIso(), total: false },
      },
    ]);
  });

  it('"Resgatei tudo" aceita mais que o valor atual e mostra o rendimento final', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Resgatar');
    await escrever('Quanto caiu na conta?', '2150');
    expect(within(dialogo()).queryByRole('note')).toBeNull();
    await userEvent.click(within(dialogo()).getByRole('checkbox', { name: 'Resgatei tudo' }));
    expect(within(dialogo()).getByRole('note')).toHaveTextContent(
      'O produto fica zerado. Rendimento final: +R$ 150,00.',
    );
    await confirmar('Resgatar');
    await semDialogo();
    expect(screen.getByText('Resgate total registrado.')).toBeInTheDocument();
    expect(escritas[0].corpo).toMatchObject({ valor: '2150.00', total: true });
  });

  it('a recusa aparece no diálogo aberto', async () => {
    await abrir({
      produto: detalhe(),
      recusa: () => erroJson(422, 'Este produto vale R$ 2.096,10 no ContAI.'),
    });
    await clicar('Resgatar');
    await escrever('Quanto caiu na conta?', '9000');
    await confirmar('Resgatar');
    expect(await within(dialogo()).findByRole('alert')).toHaveTextContent('Este produto vale');
  });

  it('a recusa some quando a pessoa corrige o valor ou marca "Resgatei tudo"', async () => {
    await abrir({ produto: detalhe(), recusa: () => erroJson(422, 'Este produto vale menos.') });
    await clicar('Resgatar');
    await escrever('Quanto caiu na conta?', '9000');
    await confirmar('Resgatar');
    await within(dialogo()).findByRole('alert');
    await userEvent.click(within(dialogo()).getByLabelText('Resgatei tudo'));
    expect(within(dialogo()).queryByRole('alert')).toBeNull();
    expect(within(dialogo()).getByLabelText('Quanto caiu na conta?')).toHaveValue('9000');

    await confirmar('Resgatar');
    await within(dialogo()).findByRole('alert');
    await escrever('Quanto caiu na conta?', '1');
    expect(within(dialogo()).queryByRole('alert')).toBeNull();
  });
});

describe('Atualizar valor', () => {
  it('orienta o valor líquido, mostra a diferença e envia', async () => {
    const { escritas } = await abrir({
      produto: detalhe(),
      depois: detalhe({ valorAtual: '2164.35' }),
    });
    await clicar('Atualizar valor');
    expect(dialogo()).toHaveTextContent('valor líquido');
    expect(dialogo()).toHaveTextContent('Hoje no ContAI: R$ 2.096,10');
    await escrever('Quanto vale?', '2164,35');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent(
      '+R$ 68,25 desde a última informação. Não mexe no saldo das contas.',
    );
    await confirmar('Salvar valor');
    await semDialogo();
    expect(resumo()).toHaveTextContent('R$ 2.164,35');
    expect(screen.getByText('Valor atualizado.')).toBeInTheDocument();
    expect(escritas).toEqual([
      {
        metodo: 'POST',
        rota: '/api/investimentos/p-1/valores',
        corpo: { valor: '2164.35', data: hojeIso() },
      },
    ]);
  });

  it('com data anterior à do último valor, avisa que entra só no histórico', async () => {
    await abrir({ produto: detalhe() });
    await clicar('Atualizar valor');
    await escrever('Quanto vale?', '2000');
    mudarData('2026-12-19');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('entra só no histórico');
  });

  it('a recusa aparece no diálogo aberto, e o valor vazio nem é enviado', async () => {
    const { escritas } = await abrir({
      produto: detalhe(),
      recusa: () => erroJson(422, 'A data não pode ser antes do cadastro.'),
    });
    await clicar('Atualizar valor');
    await confirmar('Salvar valor');
    expect(await within(dialogo()).findByText('Informe o valor.')).toBeInTheDocument();
    expect(escritas).toEqual([]);
    await escrever('Quanto vale?', '2000');
    await confirmar('Salvar valor');
    expect(await within(dialogo()).findByRole('alert')).toHaveTextContent('antes do cadastro');
  });
});

describe('Valores ocultos', () => {
  it('nem o histórico nem as prévias revelam número, sinal ou cor', async () => {
    await abrir({
      produto: detalhe({ historico: [itemFalso({ variacao: '0.00' }), aplicacaoFalsa()] }),
    });
    act(() => ocultarValores(true));
    const semRevelar = () => {
      const tela = document.querySelector('main')!.cloneNode(true) as HTMLElement;
      // O botão de excluir fica vermelho ao passar o mouse, o que não diz nada sobre o valor
      tela.querySelectorAll('button').forEach((botao) => botao.remove());
      expect(tela.textContent).not.toMatch(/\d,\d\d|[+-]R\$|Sem mudança/);
      expect(tela.innerHTML).not.toMatch(/text-sucesso|text-erro/);
    };
    semRevelar();

    await clicar('Aplicar');
    await escrever('Valor', '500');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent(/Nubank: R\$ ••••.*→ R\$ ••••/);
    semRevelar();
    await confirmar('Cancelar');

    await clicar('Resgatar');
    await escrever('Quanto caiu na conta?', '3000');
    await userEvent.click(within(dialogo()).getByRole('checkbox'));
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('Rendimento final: R$ ••••');
    semRevelar();
    await confirmar('Cancelar');

    await clicar('Atualizar valor');
    await escrever('Quanto vale?', '1');
    expect(within(dialogo()).getByRole('note')).toHaveTextContent('R$ ••••');
    semRevelar();
  });
});

describe('Produto', () => {
  it('editar envia todos os campos', async () => {
    const { escritas } = await abrir({ produto: detalhe(), depois: detalhe({ nome: 'CDB 2030' }) });
    await clicar('Editar');
    await userEvent.clear(within(dialogo()).getByLabelText('Nome do produto'));
    await escrever('Nome do produto', 'CDB 2030');
    await userEvent.clear(within(dialogo()).getByLabelText('Instituição (opcional)'));
    await confirmar('Salvar');
    expect(await screen.findByRole('heading', { name: 'CDB 2030' })).toBeInTheDocument();
    expect(escritas).toEqual([
      {
        metodo: 'PUT',
        rota: '/api/investimentos/p-1',
        corpo: { nome: 'CDB 2030', tipo: 'CDB', instituicao: null, aplicadoInicial: '1500.00' },
      },
    ]);
  });

  it('um inicial negativo antigo não aparece e volta como está', async () => {
    const { escritas } = await abrir({ produto: detalhe({ aplicadoInicial: '-10.00' }) });
    await clicar('Editar');
    expect(within(dialogo()).queryByLabelText('Já estava aplicado no cadastro')).toBeNull();
    await confirmar('Salvar');
    await semDialogo();
    expect(escritas[0].corpo).toMatchObject({ aplicadoInicial: '-10.00' });
  });

  it('a recusa de editar aparece no diálogo aberto', async () => {
    await abrir({ produto: detalhe(), recusa: () => erroJson(422, 'Ficaria negativo.') });
    await clicar('Editar');
    await confirmar('Salvar');
    expect(await within(dialogo()).findByRole('alert')).toHaveTextContent('Ficaria negativo.');
  });

  it('excluir volta para a lista sem buscar o produto de novo', async () => {
    const { fetchMock } = await abrir({ produto: detalhe({ historico: [] }) });
    const buscas = () =>
      fetchMock.mock.calls.filter(
        ([url, init]) => String(url) === '/api/investimentos/p-1' && !init?.method,
      ).length;
    const antes = buscas();
    await clicar('Excluir');
    await confirmar('Excluir produto');
    expect(await screen.findByText('Você ainda não tem produtos.')).toBeInTheDocument();
    expect(screen.getByText('Produto CDB 2028 excluído.')).toBeInTheDocument();
    expect(buscas()).toBe(antes);
  });

  it('com movimentações, Excluir já oferece arquivar, sem tentar excluir', async () => {
    const { escritas } = await abrir({ produto: detalhe() });
    await clicar('Excluir');
    expect(screen.getByRole('dialog', { name: 'Arquivar produto' })).toHaveTextContent(
      'não pode ser excluído',
    );
    expect(escritas).toEqual([]);
  });

  it('só com valor informado, ainda dá para excluir', async () => {
    await abrir({ produto: detalhe({ historico: [itemFalso()] }) });
    await clicar('Excluir');
    expect(screen.getByRole('dialog', { name: 'Excluir produto' })).toBeInTheDocument();
  });

  it('se a API recusar excluir por uma movimentação que a tela não conhece, troca para arquivar', async () => {
    let recusar = true;
    const { escritas } = await abrir({
      produto: detalhe({ historico: [] }),
      recusa: () =>
        recusar
          ? erroJson(422, 'Este produto tem movimentações e não pode ser excluído.')
          : new Response(null, { status: 204 }),
    });
    await clicar('Excluir');
    await confirmar('Excluir produto');
    expect(await screen.findByRole('dialog', { name: 'Arquivar produto' })).toHaveTextContent(
      'tem movimentações',
    );
    recusar = false;
    await confirmar('Arquivar produto');
    expect(await screen.findByText('Você ainda não tem produtos.')).toBeInTheDocument();
    expect(screen.getByText('Produto CDB 2028 arquivado.')).toBeInTheDocument();
    expect(escritas.map((e) => e.rota)).toEqual([
      '/api/investimentos/p-1',
      '/api/investimentos/p-1/arquivar',
    ]);
  });
});
