import { lazy, Suspense } from 'react';
import { Route, Routes } from 'react-router-dom';
import { Layout } from '@/components/layout/Layout';
import { PaginaVazia } from '@/components/PaginaVazia';
import { Carregando } from '@/components/ui/Carregando';
import {
  ExigeSessao,
  SomenteAdmin,
  SomenteVisitante,
} from '@/features/auth/components/GuardasDeRota';
import { UsuarioLogado } from '@/features/auth/components/UsuarioLogado';
import { TELAS } from '@/features/auth/lib/sessao';
import { NaoEncontrada } from '@/pages/NaoEncontrada';

const Entrar = lazy(() =>
  import('@/features/auth/pages/Entrar').then((m) => ({ default: m.Entrar })),
);
const Cadastro = lazy(() =>
  import('@/features/auth/pages/Cadastro').then((m) => ({ default: m.Cadastro })),
);
const TrocarSenha = lazy(() =>
  import('@/features/auth/pages/TrocarSenha').then((m) => ({ default: m.TrocarSenha })),
);
const AguardandoAprovacao = lazy(() =>
  import('@/features/auth/pages/AguardandoAprovacao').then((m) => ({
    default: m.AguardandoAprovacao,
  })),
);
const AcessoRecusado = lazy(() =>
  import('@/features/auth/pages/AcessoRecusado').then((m) => ({ default: m.AcessoRecusado })),
);
const Dashboard = lazy(() => import('@/pages/Dashboard').then((m) => ({ default: m.Dashboard })));

function App() {
  return (
    <Suspense fallback={<Carregando />}>
      <Routes>
        <Route element={<SomenteVisitante />}>
          <Route path={TELAS.login} element={<Entrar />} />
          <Route path={TELAS.cadastro} element={<Cadastro />} />
        </Route>

        <Route element={<ExigeSessao />}>
          <Route path={TELAS.trocarSenha} element={<TrocarSenha />} />
          <Route path={TELAS.aguardandoAprovacao} element={<AguardandoAprovacao />} />
          <Route path={TELAS.acessoRecusado} element={<AcessoRecusado />} />

          <Route element={<Layout acoesDoCabecalho={<UsuarioLogado />} />}>
            <Route index element={<Dashboard />} />
            <Route path="lancamentos" element={<PaginaVazia titulo="Lançamentos" />} />
            <Route path="contas" element={<PaginaVazia titulo="Contas" />} />
            <Route path="cartoes" element={<PaginaVazia titulo="Cartões" />} />
            <Route path="categorias" element={<PaginaVazia titulo="Categorias" />} />
            <Route element={<SomenteAdmin />}>
              <Route path="admin" element={<PaginaVazia titulo="Administração" />} />
            </Route>
            <Route path="*" element={<NaoEncontrada />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  );
}

export default App;
