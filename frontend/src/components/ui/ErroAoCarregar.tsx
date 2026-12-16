type Props = { mensagem: string; aoTentarDeNovo: () => void };

/** Erro de uma consulta, com botão para buscar de novo. */
export function ErroAoCarregar({ mensagem, aoTentarDeNovo }: Props) {
  return (
    <div role="alert" className="space-y-2 rounded-campo bg-erro-fundo p-4 text-erro">
      <p>{mensagem}</p>
      <button type="button" className="font-semibold underline" onClick={aoTentarDeNovo}>
        Tentar de novo
      </button>
    </div>
  );
}
