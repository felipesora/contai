type Props = { mensagem: string; aoTentarDeNovo: () => void };

/** Erro de uma consulta, com botão para buscar de novo. */
export function ErroAoCarregar({ mensagem, aoTentarDeNovo }: Props) {
  return (
    <div role="alert" className="rounded-campo bg-erro-fundo p-4 text-erro">
      <p>{mensagem}</p>
      <button
        type="button"
        className="min-h-11 font-semibold underline underline-offset-4"
        onClick={aoTentarDeNovo}
      >
        Tentar de novo
      </button>
    </div>
  );
}
