import { Route, Routes } from 'react-router-dom';
import { Layout } from '@/components/layout/Layout';
import { PaginaVazia } from '@/components/PaginaVazia';
import { Dashboard } from '@/pages/Dashboard';
import { NaoEncontrada } from '@/pages/NaoEncontrada';

function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="lancamentos" element={<PaginaVazia titulo="Lançamentos" />} />
        <Route path="contas" element={<PaginaVazia titulo="Contas" />} />
        <Route path="cartoes" element={<PaginaVazia titulo="Cartões" />} />
        <Route path="categorias" element={<PaginaVazia titulo="Categorias" />} />
        <Route path="*" element={<NaoEncontrada />} />
      </Route>
    </Routes>
  );
}

export default App;
