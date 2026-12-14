import { Route, Routes } from 'react-router-dom';
import { ExigeSessao, SomenteAdmin, SomenteVisitante } from '@/components/auth/GuardasDeRota';
import { Layout } from '@/components/layout/Layout';
import { PaginaVazia } from '@/components/PaginaVazia';
import { TELAS } from '@/lib/sessao';
import { Cadastro } from '@/pages/Cadastro';
import { Dashboard } from '@/pages/Dashboard';
import { Entrar } from '@/pages/Entrar';
import { NaoEncontrada } from '@/pages/NaoEncontrada';

function App() {
  return (
    <Routes>
      <Route element={<SomenteVisitante />}>
        <Route path={TELAS.login} element={<Entrar />} />
        <Route path={TELAS.cadastro} element={<Cadastro />} />
      </Route>

      <Route element={<ExigeSessao />}>
        <Route path={TELAS.trocarSenha} element={<PaginaVazia titulo="Trocar senha" />} />
        <Route
          path={TELAS.aguardandoAprovacao}
          element={<PaginaVazia titulo="Aguardando aprovação" />}
        />
        <Route path={TELAS.acessoRecusado} element={<PaginaVazia titulo="Acesso recusado" />} />

        <Route element={<Layout />}>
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
  );
}

export default App;
