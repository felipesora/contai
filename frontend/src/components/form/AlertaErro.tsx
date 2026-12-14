export function AlertaErro({ mensagem }: { mensagem: string }) {
  return (
    <p role="alert" className="rounded-md bg-red-50 p-3 text-sm text-red-700">
      {mensagem}
    </p>
  );
}