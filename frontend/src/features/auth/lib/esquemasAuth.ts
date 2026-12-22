import { z } from 'zod';

const MINIMO_CARACTERES_SENHA = 8;
const MAXIMO_BYTES_SENHA = 72;

export const DICA_SENHA = `No mínimo ${MINIMO_CARACTERES_SENHA} caracteres. Uma frase curta é mais segura e fácil de lembrar.`;

/** As senhas muito comuns são recusadas só pelo backend: uma cópia da lista aqui sairia de sincronia. */
export const esquemaSenhaNova = z
  .string()
  .refine((s) => [...s].length >= MINIMO_CARACTERES_SENHA, {
    error: `A senha precisa ter no mínimo ${MINIMO_CARACTERES_SENHA} caracteres.`,
  })
  .refine((s) => new TextEncoder().encode(s).length <= MAXIMO_BYTES_SENHA, {
    error: `A senha pode ter no máximo ${MAXIMO_BYTES_SENHA} bytes. Use uma senha mais curta.`,
  });

const esquemaConfirmacao = z.string().min(1, { error: 'Confirme a senha.' });
const CONFIRMACAO_NAO_CONFERE = { error: 'As senhas não conferem.', path: ['confirmacaoSenha'] };

const esquemaEmail = z
  .email({ error: 'Informe um e-mail válido.' })
  .max(255, { error: 'O e-mail pode ter no máximo 255 caracteres.' });

export const esquemaEntrar = z.object({
  email: esquemaEmail,
  senha: z.string().min(1, { error: 'Informe a senha.' }),
});

export const esquemaCadastro = z
  .object({
    nome: z
      .string()
      .trim()
      .min(1, { error: 'Informe seu nome.' })
      .max(150, { error: 'O nome pode ter no máximo 150 caracteres.' }),
    email: esquemaEmail,
    senha: esquemaSenhaNova,
    confirmacaoSenha: esquemaConfirmacao,
  })
  .refine((dados) => dados.senha === dados.confirmacaoSenha, CONFIRMACAO_NAO_CONFERE);

/** A troca obrigatória pede a senha temporária; a troca por vontade própria, a senha atual. */
function criarEsquemaTrocarSenha(mensagemSemSenhaAtual: string) {
  return z
    .object({
      senhaAtual: z.string().min(1, { error: mensagemSemSenhaAtual }),
      novaSenha: esquemaSenhaNova,
      confirmacaoSenha: esquemaConfirmacao,
    })
    .refine((dados) => dados.novaSenha === dados.confirmacaoSenha, CONFIRMACAO_NAO_CONFERE)
    .refine((dados) => dados.novaSenha !== dados.senhaAtual, {
      error: 'A nova senha precisa ser diferente da atual.',
      path: ['novaSenha'],
    });
}

export const esquemaTrocarSenha = criarEsquemaTrocarSenha('Informe a senha temporária.');
export const esquemaAlterarSenha = criarEsquemaTrocarSenha('Informe a senha atual.');

export type FormEntrar = z.infer<typeof esquemaEntrar>;
export type FormCadastro = z.infer<typeof esquemaCadastro>;
export type FormTrocarSenha = z.infer<typeof esquemaTrocarSenha>;
