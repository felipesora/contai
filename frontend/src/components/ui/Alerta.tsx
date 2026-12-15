type Tipo = 'erro' | 'sucesso';

const ESTILOS: Record<Tipo, string> = {
  erro: 'bg-erro-fundo text-erro',
  sucesso: 'bg-sucesso-fundo text-sucesso',
};

type Props = { tipo: Tipo; children: string };

export function Alerta({ tipo, children }: Props) {
  return (
    <p
      role={tipo === 'erro' ? 'alert' : 'status'}
      className={`rounded-campo p-3 text-sm font-medium ${ESTILOS[tipo]}`}
    >
      {children}
    </p>
  );
}
