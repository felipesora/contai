import { useHealth } from '@/hooks/useHealth';

/** Mostra se o backend está no ar, tratando carregando, erro e sucesso. */
export function StatusApi() {
  const { data, isPending, isError, error } = useHealth();

  if (isPending) {
    return <p className="text-slate-500">Verificando API…</p>;
  }

  if (isError || data.status !== 'UP') {
    return (
      <p role="alert" className="rounded-md bg-red-50 p-3 text-red-700">
        API indisponível{isError ? `: ${error.message}` : ''}
      </p>
    );
  }

  return <p className="rounded-md bg-emerald-50 p-3 text-emerald-700">API ok ✅ (v2)</p>;
}
