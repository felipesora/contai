import { z } from 'zod';
import { TIPOS_CATEGORIA } from '@/api/categorias';

const MAXIMO_NOME = 100;

const nome = z
  .string()
  .trim()
  .min(1, { error: 'Informe o nome da categoria.' })
  .max(MAXIMO_NOME, { error: `Use no máximo ${MAXIMO_NOME} caracteres.` });

export const esquemaNovaCategoria = z.object({
  nome,
  tipo: z.enum(TIPOS_CATEGORIA, { error: 'Escolha se é de despesa ou de receita.' }),
});

export const esquemaRenomearCategoria = z.object({ nome });

export type FormNovaCategoria = z.infer<typeof esquemaNovaCategoria>;
export type FormRenomearCategoria = z.infer<typeof esquemaRenomearCategoria>;

export const ROTULOS_TIPO_CATEGORIA = { DESPESA: 'Despesa', RECEITA: 'Receita' } as const;
