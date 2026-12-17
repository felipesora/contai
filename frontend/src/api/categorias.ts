import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaValor } from '@/api/esquemas';
import { ROTAS_CATEGORIAS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { Mes } from '@/lib/mes';

export const TIPOS_CATEGORIA = ['DESPESA', 'RECEITA'] as const;

export const esquemaCategoria = z.object({
  id: z.string(),
  nome: z.string(),
  tipo: z.enum(TIPOS_CATEGORIA),
  arquivada: z.boolean(),
});

/** `categoria: null` é o "Sem categoria". O total tem sinal, como o lançamento. */
export const esquemaTotalDoMes = z.object({
  categoria: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
  tipo: z.enum(TIPOS_CATEGORIA),
  total: esquemaValor,
});

export type Categoria = z.infer<typeof esquemaCategoria>;
export type TipoCategoria = Categoria['tipo'];
export type TotalDoMes = z.infer<typeof esquemaTotalDoMes>;

export type DadosNovaCategoria = { nome: string; tipo: TipoCategoria };

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

/** Ativas, em ordem de tipo e nome. */
export async function listarCategorias() {
  return validarResposta(
    z.array(esquemaCategoria),
    await api<unknown>(ROTAS_CATEGORIAS.categorias),
  );
}

export async function listarCategoriasArquivadas() {
  return validarResposta(
    z.array(esquemaCategoria),
    await api<unknown>(ROTAS_CATEGORIAS.arquivadas),
  );
}

/** Só as categorias com lançamento no mês, arquivadas inclusive. */
export async function listarTotaisDoMes(mes: Mes) {
  return validarResposta(
    z.array(esquemaTotalDoMes),
    await api<unknown>(ROTAS_CATEGORIAS.totais(mes)),
  );
}

/** Nome repetido no mesmo tipo, mesmo de uma arquivada: 422. */
export async function criarCategoria(dados: DadosNovaCategoria) {
  return validarResposta(
    esquemaCategoria,
    await api<unknown>(ROTAS_CATEGORIAS.categorias, enviar('POST', dados)),
  );
}

/** Só o nome muda: o tipo é fixo desde a criação. */
export async function renomearCategoria(categoriaId: string, nome: string) {
  const resposta = await api<unknown>(
    ROTAS_CATEGORIAS.categoria(categoriaId),
    enviar('PUT', { nome }),
  );
  return validarResposta(esquemaCategoria, resposta);
}

export async function arquivarCategoria(categoriaId: string) {
  await api<void>(ROTAS_CATEGORIAS.arquivar(categoriaId), { method: 'POST' });
}

export async function desarquivarCategoria(categoriaId: string) {
  await api<void>(ROTAS_CATEGORIAS.desarquivar(categoriaId), { method: 'POST' });
}

/** Só categoria que nenhum lançamento usa; se algum usa, a API responde 422. */
export async function excluirCategoria(categoriaId: string) {
  await api<void>(ROTAS_CATEGORIAS.categoria(categoriaId), { method: 'DELETE' });
}
