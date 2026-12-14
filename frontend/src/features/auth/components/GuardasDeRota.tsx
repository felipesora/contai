import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { lerEstadoLogin, type EstadoTelaLogin } from '@/features/auth/lib/estadoLogin';
import { destinoDaSessao, TELAS, TELAS_DE_SITUACAO } from '@/features/auth/lib/sessao';
import { NaoEncontrada } from '@/pages/NaoEncontrada';

type PropsErro = { mensagem: string; aoTentarDeNovo: () => void };

function ErroAoVerificarSessao({ mensagem, aoTentarDeNovo }: PropsErro) {
  return (
    <div role="alert" className="m-6 space-y-2 rounded-campo bg-erro-fundo p-4 text-erro">
      <p>Não foi possível verificar sua sessão: {mensagem}</p>
      <button type="button" className="font-semibold underline" onClick={aoTentarDeNovo}>
        Tentar de novo
      </button>
    </div>
  );
}

export function ExigeSessao() {
  const { data: usuario, isPending, isError, error, refetch } = useSessao();
  const { pathname, search } = useLocation();

  if (isPending) return <Carregando />;
  if (isError) return <ErroAoVerificarSessao mensagem={error.message} aoTentarDeNovo={refetch} />;

  const destino = destinoDaSessao(usuario);

  if (destino === TELAS.login) {
    const estado: EstadoTelaLogin = { voltarPara: pathname + search };
    return <Navigate to={TELAS.login} replace state={estado} />;
  }

  if (destino === TELAS.inicio) {
    if (TELAS_DE_SITUACAO.includes(pathname)) return <Navigate to={TELAS.inicio} replace />;
    return <Outlet />;
  }

  if (pathname !== destino) return <Navigate to={destino} replace />;
  return <Outlet />;
}

export function SomenteVisitante() {
  const { data: usuario, isPending } = useSessao();
  const { voltarPara } = lerEstadoLogin(useLocation().state);

  if (isPending) return <Carregando />;

  if (usuario) {
    const destino = destinoDaSessao(usuario);
    return <Navigate to={destino === TELAS.inicio && voltarPara ? voltarPara : destino} replace />;
  }

  return <Outlet />;
}

export function SomenteAdmin() {
  const { data: usuario } = useSessao();
  return usuario?.papel === 'ADMIN' ? <Outlet /> : <NaoEncontrada />;
}
