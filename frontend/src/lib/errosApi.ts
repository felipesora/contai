import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ApiError } from '@/api/client';

const MUITAS_TENTATIVAS = 'Muitas tentativas. Aguarde um pouco e tente de novo.';
const ERRO_DESCONHECIDO = 'Algo deu errado. Tente de novo.';

export function mensagemErro(erro: unknown): string {
  if (erro instanceof ApiError) {
    return erro.status === 429 ? MUITAS_TENTATIVAS : erro.message;
  }
  return ERRO_DESCONHECIDO;
}

type ErroDeCampo<T extends FieldValues> = { campo: Path<T>; mensagem: string };

/** Erros de validação do backend (ErroResponse.campos) que pertencem a campos deste formulário. */
export function errosDeCampo<T extends FieldValues>(
  erro: unknown,
  camposDoFormulario: readonly Path<T>[],
): ErroDeCampo<T>[] {
  if (!(erro instanceof ApiError)) return [];

  const ehCampoDoFormulario = (campo: string): campo is Path<T> =>
    camposDoFormulario.some((c) => c === campo);

  return (erro.corpo?.campos ?? []).flatMap(({ campo, mensagem }) =>
    ehCampoDoFormulario(campo) ? [{ campo, mensagem }] : [],
  );
}

/** Mostra os erros do backend embaixo dos campos, como os do Zod. */
export function aplicarErrosDoBackend<T extends FieldValues>(
  erro: unknown,
  setError: UseFormSetError<T>,
  camposDoFormulario: readonly Path<T>[],
) {
  for (const { campo, mensagem } of errosDeCampo(erro, camposDoFormulario)) {
    setError(campo, { message: mensagem });
  }
}
