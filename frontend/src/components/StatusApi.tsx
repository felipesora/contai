import { useHealth } from '@/hooks/useHealth';

/** Mostra se o backend está no ar, tratando carregando, erro e sucesso. */
export function StatusApi() {
  const { data, isPending, isError, error } = useHealth();

  if (isPending) {
    return <p className="text-texto-suave">Verificando API…</p>;
  }

  if (isError || data.status !== 'UP') {
    return (
      <p role="alert" className="rounded-campo bg-erro-fundo p-3 text-erro">
        API indisponível{isError ? `: ${error.message}` : ''}
      </p>
    );
  }

  return <p className="rounded-campo bg-sucesso-fundo p-3 text-sucesso">API ok ✅ (v2)</p>;
}
