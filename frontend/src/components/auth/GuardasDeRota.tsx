import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useSessao } from '@/hooks/useSessao';
import { destinoDaSessao, TELAS, TELAS_DE_SITUACAO } from '@/lib/sessao';
import { NaoEncontrada } from '@/pages/NaoEncontrada';

function CarregandoSessao() {
  return <p className="p-6 text-slate-500">Carregando…</p>;
}


export function ExigeSessao() {
  const { data: usuario, isPending, isError, error, refetch } = useSessao();
  const { pathname } = useLocation();

  if (isPending) return <CarregandoSessao />;

  if (isError) {
    return (
      <div role="alert" className="m-6 space-y-2 rounded-md bg-red-50 p-4 text-red-700">
        <p>Não foi possível verificar sua sessão: {error.message}</p>
        <button type="button" className="underline" onClick={() => refetch()}>
          Tentar de novo
        </button>
      </div>
    );
  }

  const destino = destinoDaSessao(usuario);

  if (destino === TELAS.inicio) {
    if (TELAS_DE_SITUACAO.includes(pathname)) return <Navigate to={TELAS.inicio} replace />;
    return <Outlet />;
  }

  if (pathname !== destino) return <Navigate to={destino} replace />;
  return <Outlet />;
}

export function SomenteVisitante() {
  const { data: usuario, isPending } = useSessao();

  if (isPending) return <CarregandoSessao />;
  if (usuario) return <Navigate to={destinoDaSessao(usuario)} replace />;
  return <Outlet />;
}

export function SomenteAdmin() {
  const { data: usuario } = useSessao();
  return usuario?.papel === 'ADMIN' ? <Outlet /> : <NaoEncontrada />;
}