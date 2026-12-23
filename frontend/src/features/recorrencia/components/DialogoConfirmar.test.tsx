import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import {
  backendRecorrencias,
  contaFalsa,
  previstoFalso,
} from '@/features/recorrencia/test/backendRecorrencias';
import { dataSugeridaParaConfirmar } from '@/features/recorrencia/lib/previstos';
import { hojeIso } from '@/lib/datas';
import { formatarMoeda } from '@/lib/formatadores';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

// O caso da issue: a conta foi criada depois da data em que o salário estava previsto
const nubank = contaFalsa({
  id: 'c-1',
  nome: 'Nubank',
  saldoInformado: '1000.00',
  dataReferencia: '2020-06-19',
});
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú', dataReferencia: '2020-06-01' });
const salario = previstoFalso({
  recorrenciaId: 'r-9',
  mesReferencia: '2020-06',
  nome: 'Salário',
  tipo: 'RECEITA',
  situacao: 'ATRASADO',
  data: '2020-06-04',
  valor: '5000.00',
});
const urlConfirmar = ROTAS_RECORRENCIAS.previsto('r-9', '2020-06', 'confirmar');

const perguntaReceita = `Esse dinheiro já estava no saldo de ${formatarMoeda('1000.00')} que você informou em 19/06/2020?`;

async function abrir(previsto: Previsto = salario, contas = [nubank, itau]) {
  const backend = backendRecorrencias({
    contas,
    extras: { [urlConfirmar]: () => Response.json({}, { status: 201 }) },
  });
  const aoConcluir = vi.fn();
  renderComApp(
    <DialogoConfirmar
      previsto={previsto}
      dataSugerida={dataSugeridaParaConfirmar(previsto)}
      aoConcluir={aoConcluir}
      aoCancelar={vi.fn()}
    />,
  );
  const dialogo = screen.getByRole('dialog');
  await within(dialogo).findByRole('option', { name: contas.at(-1)!.nome });
  return { ...backend, aoConcluir, dialogo };
}

const radio = (dialogo: HTMLElement, nome: 'Sim' | 'Não') =>
  within(dialogo).getByRole('radio', { name: nome });
const enviar = (dialogo: HTMLElement, texto = 'Recebi') =>
  userEvent.click(within(dialogo).getByRole('button', { name: texto }));

describe('DialogoConfirmar', () => {
  it('data anterior à referência pergunta, com o valor e a data da conta, sem resposta marcada', async () => {
    const { dialogo } = await abrir();
    const pergunta = within(dialogo).getByRole('group', { name: perguntaReceita });
    expect(within(pergunta).getByRole('radio', { name: 'Sim' })).not.toBeChecked();
    expect(within(pergunta).getByRole('radio', { name: 'Não' })).not.toBeChecked();
    expect(dialogo).toHaveTextContent('Confirmar cria uma receita na conta escolhida.');
    expect(within(dialogo).queryByText(/antes do saldo que você informou/)).not.toBeInTheDocument();
  });

  it('para despesa, pergunta se o pagamento já tinha saído do saldo', async () => {
    const aluguel = { ...salario, nome: 'Aluguel', tipo: 'DESPESA' as const, valor: '-1500.00' };
    const { dialogo } = await abrir(aluguel);
    expect(
      within(dialogo).getByRole('group', {
        name: `Esse pagamento já tinha saído do saldo de ${formatarMoeda('1000.00')} que você informou em 19/06/2020?`,
      }),
    ).toBeInTheDocument();
    await userEvent.click(radio(dialogo, 'Não'));
    expect(within(dialogo).getByLabelText('Em que dia você pagou?')).toHaveValue(hojeIso());
  });

  it('"Sim" envia a data prevista e diz que o saldo não muda', async () => {
    const { dialogo, corpos, aoConcluir } = await abrir();
    await userEvent.click(radio(dialogo, 'Sim'));
    expect(within(dialogo).getByRole('note')).toHaveTextContent(
      'O saldo da conta não muda. O lançamento entra só no histórico.',
    );
    await enviar(dialogo);

    await waitFor(() => expect(aoConcluir).toHaveBeenCalledWith('2020-06-04'));
    expect(corpos[urlConfirmar]).toEqual({
      valor: '5000.00',
      data: '2020-06-04',
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
  });

  it('"Não" troca a data por hoje, mantém a pergunta e envia sem incluir no saldo inicial', async () => {
    const { dialogo, corpos, aoConcluir } = await abrir();
    await userEvent.click(radio(dialogo, 'Não'));

    expect(within(dialogo).getByLabelText('Em que dia caiu?')).toHaveValue(hojeIso());
    expect(within(dialogo).getByRole('group', { name: perguntaReceita })).toBeInTheDocument();
    expect(radio(dialogo, 'Não')).toBeChecked();
    expect(within(dialogo).getByRole('note')).toHaveTextContent(
      'O saldo da conta muda em R$ 5.000,00.',
    );
    await enviar(dialogo);

    await waitFor(() => expect(aoConcluir).toHaveBeenCalledWith(hojeIso()));
    expect(corpos[urlConfirmar]).toEqual({
      valor: '5000.00',
      data: hojeIso(),
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
  });

  it('referência hoje: o "Não" já responde à pergunta do mesmo dia', async () => {
    const deHoje = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: hojeIso() });
    const { dialogo, corpos, aoConcluir } = await abrir(salario, [deHoje, itau]);
    await userEvent.click(radio(dialogo, 'Não'));

    expect(within(dialogo).getAllByRole('group')).toHaveLength(1);
    expect(
      within(dialogo).queryByRole('group', { name: /Esse valor já estava/ }),
    ).not.toBeInTheDocument();
    await enviar(dialogo);

    await waitFor(() => expect(aoConcluir).toHaveBeenCalled());
    expect(corpos[urlConfirmar]).toMatchObject({ data: hojeIso(), incluidoNoSaldoInicial: false });
  });

  it('sem resposta, não envia e mostra o erro na pergunta', async () => {
    const { dialogo, fetchMock } = await abrir();
    await enviar(dialogo);

    expect(
      await within(dialogo).findByText('Responda se esse valor já estava no saldo.'),
    ).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => String(url) === urlConfirmar)).toBe(false);
  });

  it('"Não" com data anterior à referência mostra o erro na data', async () => {
    const { dialogo, fetchMock } = await abrir();
    await userEvent.click(radio(dialogo, 'Não'));
    const data = within(dialogo).getByLabelText('Em que dia caiu?');
    await userEvent.clear(data);
    await userEvent.type(data, '2020-06-18');
    await enviar(dialogo);

    expect(
      await within(dialogo).findByText(
        'Se não estava no saldo, a data precisa ser de 19/06/2020 em diante.',
      ),
    ).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => String(url) === urlConfirmar)).toBe(false);
  });

  it('de "Não" para "Sim" devolve a data que estava antes', async () => {
    const { dialogo } = await abrir();
    await userEvent.click(radio(dialogo, 'Não'));
    await userEvent.click(radio(dialogo, 'Sim'));
    expect(within(dialogo).getByLabelText('Data')).toHaveValue('2020-06-04');
  });

  it('trocar a conta limpa a resposta e refaz a pergunta', async () => {
    const { dialogo } = await abrir();
    await userEvent.click(radio(dialogo, 'Não'));

    // A referência do Itaú é anterior à data prevista: a data volta e a pergunta some
    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-2');
    expect(within(dialogo).getByLabelText('Data')).toHaveValue('2020-06-04');
    expect(within(dialogo).queryByRole('group')).not.toBeInTheDocument();

    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-1');
    expect(within(dialogo).getByRole('group', { name: perguntaReceita })).toBeInTheDocument();
    expect(radio(dialogo, 'Não')).not.toBeChecked();
    expect(radio(dialogo, 'Sim')).not.toBeChecked();
  });

  it('data igual ou depois da referência continua como antes: sem pergunta nova', async () => {
    const naReferencia = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-06-04' });
    const { dialogo, corpos, aoConcluir } = await abrir(salario, [naReferencia, itau]);
    expect(
      within(dialogo).getByRole('group', { name: /Esse valor já estava no saldo/ }),
    ).toBeInTheDocument();
    expect(within(dialogo).queryByRole('group', { name: perguntaReceita })).not.toBeInTheDocument();

    await userEvent.click(radio(dialogo, 'Sim'));
    await enviar(dialogo);
    await waitFor(() => expect(aoConcluir).toHaveBeenCalled());
    expect(corpos[urlConfirmar]).toMatchObject({
      data: '2020-06-04',
      incluidoNoSaldoInicial: true,
    });

    // Depois da referência: nenhuma pergunta
    await userEvent.selectOptions(within(dialogo).getByLabelText('Conta'), 'c-2');
    expect(within(dialogo).queryByRole('group')).not.toBeInTheDocument();
  });

  describe('conta de investimento', () => {
    const cdb = contaFalsa({ id: 'c-3', nome: 'CDB', tipo: 'INVESTIMENTO' });
    const noCdb = { ...salario, conta: { id: 'c-3', nome: 'CDB', arquivada: false } };

    it('não é oferecida', async () => {
      const { dialogo } = await abrir(salario, [cdb, nubank]);
      expect(within(dialogo).getByLabelText('Conta')).toHaveValue('c-1');
      expect(within(dialogo).queryByRole('option', { name: 'CDB' })).not.toBeInTheDocument();
    });

    it('sendo a da recorrência, o campo vem vazio, com a dica, e só confirma com outra', async () => {
      const { dialogo, corpos, aoConcluir } = await abrir(noCdb, [cdb, itau]);
      const conta = within(dialogo).getByLabelText('Conta');
      await waitFor(() => expect(conta).toHaveValue(''));
      expect(conta).toHaveAccessibleDescription(
        'A conta CDB não recebe receita nem despesa. Escolha outra.',
      );
      await enviar(dialogo);
      expect(await within(dialogo).findByText('Escolha a conta.')).toBeInTheDocument();
      expect(corpos[urlConfirmar]).toBeUndefined();

      await userEvent.selectOptions(conta, 'Itaú');
      await enviar(dialogo);
      await waitFor(() => expect(aoConcluir).toHaveBeenCalled());
      expect(corpos[urlConfirmar]).toMatchObject({ contaId: 'c-2' });
    });

    it('sem conta comum, mostra o convite no lugar do campo', async () => {
      backendRecorrencias({ contas: [cdb] });
      renderComApp(
        <DialogoConfirmar
          previsto={noCdb}
          dataSugerida="2020-06-04"
          aoConcluir={vi.fn()}
          aoCancelar={vi.fn()}
        />,
      );
      expect(await screen.findByRole('link', { name: 'Criar conta comum' })).toBeInTheDocument();
      expect(screen.queryByLabelText('Conta')).not.toBeInTheDocument();
    });
  });
});
