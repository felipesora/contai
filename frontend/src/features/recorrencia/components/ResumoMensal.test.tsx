import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import {
  backendRecorrencias,
  categoriaFalsa,
  contaFalsa,
  porMetodo,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { formatarMes, mesAtual, somarMeses } from '@/lib/mes';
import { ocultarValores } from '@/lib/valoresOcultos';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  act(() => ocultarValores(false));
  vi.restoreAllMocks();
});

const inicio = mesAtual();
const moradia = { id: 'cat-m', nome: 'Moradia' };
const assinaturas = { id: 'cat-a', nome: 'Assinaturas' };
const aluguel = recorrenciaFalsa({ id: 'r-a', categoria: moradia, inicio });
const streaming = recorrenciaFalsa({
  id: 'r-s',
  nome: 'Streaming',
  valor: '-40.00',
  categoria: assinaturas,
  inicio,
});
const antivirus = recorrenciaFalsa({
  id: 'r-v',
  nome: 'Antivírus',
  valor: '-120.00',
  frequencia: 'ANUAL',
  mesDoAno: 3,
  categoria: assinaturas,
  inicio,
});

const NOME = 'Quanto você gasta por mês';
const resumo = () => screen.findByRole('region', { name: NOME });
const abrir = () => renderComApp(<App />, { rota: '/recorrencias' });

describe('ResumoMensal', () => {
  it('mostra o total e cada categoria, com valor e quantidade escritos', async () => {
    backendRecorrencias({ contas: [contaFalsa()], ativas: [aluguel, antivirus, streaming] });
    abrir();

    const card = await resumo();
    expect(card).toHaveTextContent(/R\$\s1\.550,00Soma das despesas recorrentes de hoje/);
    const [primeira, segunda] = within(card).getAllByRole('listitem');
    expect(primeira).toHaveTextContent(/MoradiaR\$\s1\.500,001 recorrência$/);
    expect(segunda).toHaveTextContent(/AssinaturasR\$\s50,002 recorrências$/);
    expect(card).not.toHaveTextContent('Escolha uma categoria');
  });

  it('com "Sem categoria", dá a dica de escolher uma', async () => {
    backendRecorrencias({ contas: [contaFalsa()], ativas: [{ ...aluguel, categoria: null }] });
    abrir();

    expect(await resumo()).toHaveTextContent(
      /Sem categoria.*Escolha uma categoria ao editar a recorrência para separar melhor\./,
    );
  });

  it('sem despesa que se repete, o card não aparece', async () => {
    const salario = recorrenciaFalsa({ nome: 'Salário', tipo: 'RECEITA', valor: '4000.00' });
    backendRecorrencias({ contas: [contaFalsa()], ativas: [salario] });
    abrir();

    await screen.findByRole('list', { name: 'Recorrências' });
    expect(screen.queryByRole('region', { name: NOME })).not.toBeInTheDocument();
  });

  it('trocar o mês do topo não muda o resumo, mesmo depois do fim da recorrência', async () => {
    backendRecorrencias({ contas: [contaFalsa()], ativas: [{ ...aluguel, fim: inicio }] });
    abrir();
    const antes = (await resumo()).textContent;

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));

    expect(screen.getAllByText(new RegExp(formatarMes(somarMeses(inicio, 1)))).length).not.toBe(0);
    expect((await resumo()).textContent).toBe(antes);
  });

  it('com os valores ocultos, somem os valores e o tamanho das barras', async () => {
    backendRecorrencias({ contas: [contaFalsa()], ativas: [aluguel, streaming] });
    abrir();
    const card = await resumo();
    expect(card.innerHTML).toContain('width:');

    await userEvent.click(screen.getByRole('button', { name: 'Ocultar valores' }));
    expect(card).toHaveTextContent('Moradia');
    expect(card).not.toHaveTextContent(/R\$\s*\d/);
    expect(card.innerHTML).not.toContain('width:');

    await userEvent.click(screen.getByRole('button', { name: 'Mostrar valores' }));
    expect(card.innerHTML).toContain('width:');
  });

  it('criar, editar e encerrar uma recorrência atualiza o resumo', async () => {
    let ativas: Recorrencia[] = [streaming];
    const passado = somarMeses(inicio, -1);
    const criada = { ...aluguel, inicio: passado };
    backendRecorrencias({
      contas: [contaFalsa()],
      categorias: [categoriaFalsa(moradia), categoriaFalsa(assinaturas)],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencias]: porMetodo({
          GET: () => Response.json(ativas),
          POST: () => {
            ativas = [criada, streaming];
            return Response.json(criada, { status: 201 });
          },
        }),
        [ROTAS_RECORRENCIAS.recorrencia('r-a')]: porMetodo({
          PUT: () => {
            ativas = [{ ...criada, valor: '-1600.00' }, streaming];
            return Response.json(ativas[0]);
          },
        }),
        [ROTAS_RECORRENCIAS.encerrar('r-a')]: porMetodo({
          POST: () => {
            ativas = [streaming];
            return Response.json({ ...criada, fim: passado, encerrada: true });
          },
        }),
      },
    });
    abrir();
    expect(await resumo()).toHaveTextContent(/R\$\s40,00Soma/);

    await userEvent.click(screen.getByRole('link', { name: 'Nova recorrência' }));
    await userEvent.type(await screen.findByLabelText('Nome'), 'Aluguel');
    await userEvent.type(screen.getByLabelText('Valor'), '1500');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '10');
    await userEvent.click(screen.getByRole('button', { name: 'Criar recorrência' }));
    await waitFor(async () => expect(await resumo()).toHaveTextContent(/R\$\s1\.540,00Soma/));

    await userEvent.click(screen.getByRole('link', { name: 'Editar Aluguel' }));
    const valor = await screen.findByLabelText('Valor');
    await userEvent.clear(valor);
    await userEvent.type(valor, '1600');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar recorrência' }));
    await waitFor(async () => expect(await resumo()).toHaveTextContent(/R\$\s1\.640,00Soma/));

    await userEvent.click(screen.getByRole('button', { name: 'Encerrar Aluguel' }));
    const dialogo = screen.getByRole('dialog', { name: 'Encerrar recorrência' });
    await userEvent.selectOptions(within(dialogo).getByLabelText('Último mês'), passado);
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Encerrar recorrência' }));
    await waitFor(async () => expect(await resumo()).toHaveTextContent(/R\$\s40,00Soma/));
  });
});
