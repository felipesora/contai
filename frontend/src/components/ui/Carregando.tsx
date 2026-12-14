export function Carregando({ texto = 'Carregando…' }: { texto?: string }) {
  return (
    <p role="status" className="p-6 text-texto-suave">
      {texto}
    </p>
  );
}
