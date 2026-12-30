import { lazy, Suspense } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { Layout } from '@/components/layout/Layout';
import type { ItemMenu } from '@/components/layout/itensDoMenu';
import { AvisoProvider } from '@/components/ui/AvisoProvider';
import { Carregando } from '@/components/ui/Carregando';
import { ErroDeTela } from '@/components/ui/ErroDeTela';
import { IconeAdministracao, IconeConfiguracoes } from '@/components/ui/Icones';
import { BotaoSair } from '@/features/auth/components/BotaoSair';
import {
  ExigeSessao,
  SomenteAdmin,
  SomenteVisitante,
} from '@/features/auth/components/GuardasDeRota';
import { UsuarioLogado } from '@/features/auth/components/UsuarioLogado';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { TELAS } from '@/features/auth/lib/sessao';
import { TELA_ADMIN } from '@/features/admin/lib/acoesUsuario';
import { useAplicarTema } from '@/hooks/useTema';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { Mais } from '@/pages/Mais';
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
const AdministracaoUsuarios = lazy(() =>
  import('@/features/admin/pages/AdministracaoUsuarios').then((m) => ({
    default: m.AdministracaoUsuarios,
  })),
);
const Contas = lazy(() =>
  import('@/features/conta/pages/Contas').then((m) => ({ default: m.Contas })),
);
const NovaConta = lazy(() =>
  import('@/features/conta/pages/NovaConta').then((m) => ({ default: m.NovaConta })),
);
const Lancamentos = lazy(() =>
  import('@/features/conta/pages/Lancamentos').then((m) => ({ default: m.Lancamentos })),
);
const NovoLancamentoGeral = lazy(() =>
  import('@/features/conta/pages/NovoLancamentoGeral').then((m) => ({
    default: m.NovoLancamentoGeral,
  })),
);
const ExtratoConta = lazy(() =>
  import('@/features/conta/pages/ExtratoConta').then((m) => ({ default: m.ExtratoConta })),
);
const CorrigirSaldo = lazy(() =>
  import('@/features/conta/pages/CorrigirSaldo').then((m) => ({ default: m.CorrigirSaldo })),
);
const NovoLancamento = lazy(() =>
  import('@/features/conta/pages/NovoLancamento').then((m) => ({ default: m.NovoLancamento })),
);
const NovaTransferencia = lazy(() =>
  import('@/features/conta/pages/NovaTransferencia').then((m) => ({
    default: m.NovaTransferencia,
  })),
);

const ContasArquivadas = lazy(() =>
  import('@/features/conta/pages/ContasArquivadas').then((m) => ({
    default: m.ContasArquivadas,
  })),
);
const EditarConta = lazy(() =>
  import('@/features/conta/pages/EditarConta').then((m) => ({ default: m.EditarConta })),
);
const EditarLancamento = lazy(() =>
  import('@/features/conta/pages/EditarLancamento').then((m) => ({
    default: m.EditarLancamento,
  })),
);
const EditarTransferencia = lazy(() =>
  import('@/features/conta/pages/EditarTransferencia').then((m) => ({
    default: m.EditarTransferencia,
  })),
);
const Categorias = lazy(() =>
  import('@/features/categoria/pages/Categorias').then((m) => ({ default: m.Categorias })),
);
const NovaCategoria = lazy(() =>
  import('@/features/categoria/pages/NovaCategoria').then((m) => ({ default: m.NovaCategoria })),
);
const EditarCategoria = lazy(() =>
  import('@/features/categoria/pages/EditarCategoria').then((m) => ({
    default: m.EditarCategoria,
  })),
);
const CategoriasArquivadas = lazy(() =>
  import('@/features/categoria/pages/CategoriasArquivadas').then((m) => ({
    default: m.CategoriasArquivadas,
  })),
);
const Recorrencias = lazy(() =>
  import('@/features/recorrencia/pages/Recorrencias').then((m) => ({ default: m.Recorrencias })),
);
const NovaRecorrencia = lazy(() =>
  import('@/features/recorrencia/pages/NovaRecorrencia').then((m) => ({
    default: m.NovaRecorrencia,
  })),
);
const EditarRecorrencia = lazy(() =>
  import('@/features/recorrencia/pages/EditarRecorrencia').then((m) => ({
    default: m.EditarRecorrencia,
  })),
);
const RecorrenciasEncerradas = lazy(() =>
  import('@/features/recorrencia/pages/RecorrenciasEncerradas').then((m) => ({
    default: m.RecorrenciasEncerradas,
  })),
);
const Cartoes = lazy(() =>
  import('@/features/cartao/pages/Cartoes').then((m) => ({ default: m.Cartoes })),
);
const NovoCartao = lazy(() =>
  import('@/features/cartao/pages/NovoCartao').then((m) => ({ default: m.NovoCartao })),
);
const EditarCartao = lazy(() =>
  import('@/features/cartao/pages/EditarCartao').then((m) => ({ default: m.EditarCartao })),
);
const CartoesArquivados = lazy(() =>
  import('@/features/cartao/pages/CartoesArquivados').then((m) => ({
    default: m.CartoesArquivados,
  })),
);
const FaturaDoCartao = lazy(() =>
  import('@/features/cartao/pages/FaturaDoCartao').then((m) => ({ default: m.FaturaDoCartao })),
);
const NovaCompra = lazy(() =>
  import('@/features/cartao/pages/NovaCompra').then((m) => ({ default: m.NovaCompra })),
);
const ParceladaEmAndamento = lazy(() =>
  import('@/features/cartao/pages/ParceladaEmAndamento').then((m) => ({
    default: m.ParceladaEmAndamento,
  })),
);
const Parceladas = lazy(() =>
  import('@/features/cartao/pages/Parceladas').then((m) => ({ default: m.Parceladas })),
);
const EditarCompra = lazy(() =>
  import('@/features/cartao/pages/EditarCompra').then((m) => ({ default: m.EditarCompra })),
);
const Investimentos = lazy(() =>
  import('@/features/investimento/pages/Investimentos').then((m) => ({ default: m.Investimentos })),
);
const InvestimentosArquivados = lazy(() =>
  import('@/features/investimento/pages/InvestimentosArquivados').then((m) => ({
    default: m.InvestimentosArquivados,
  })),
);
const NovoInvestimento = lazy(() =>
  import('@/features/investimento/pages/NovoInvestimento').then((m) => ({
    default: m.NovoInvestimento,
  })),
);
const DetalheDoInvestimento = lazy(() =>
  import('@/features/investimento/pages/DetalheDoInvestimento').then((m) => ({
    default: m.DetalheDoInvestimento,
  })),
);
const Configuracoes = lazy(() =>
  import('@/features/auth/pages/Configuracoes').then((m) => ({ default: m.Configuracoes })),
);
const Painel = lazy(() =>
  import('@/features/painel/pages/Painel').then((m) => ({ default: m.Painel })),
);
const PossoComprar = lazy(() =>
  import('@/features/painel/pages/PossoComprar').then((m) => ({ default: m.PossoComprar })),
);

const ITEM_ADMIN: ItemMenu = {
  para: TELA_ADMIN,
  rotulo: 'Administração',
  Icone: IconeAdministracao,
};
const ITEM_CONFIGURACOES: ItemMenu = {
  para: TELAS.configuracoes,
  rotulo: 'Configurações',
  Icone: IconeConfiguracoes,
};

// Monta o layout e a tela "Mais" com o que vem das features: o compartilhado não importa delas (ADR 0020).
function useItensExtras() {
  const { data: usuario } = useSessao();
  return usuario?.papel === 'ADMIN' ? [ITEM_ADMIN, ITEM_CONFIGURACOES] : [ITEM_CONFIGURACOES];
}

function LayoutDoApp() {
  return (
    <Layout
      itensExtras={useItensExtras()}
      usuario={(recolhido) => <UsuarioLogado recolhido={recolhido} />}
    />
  );
}

function MaisDoApp() {
  return <Mais itensExtras={useItensExtras()} sair={<BotaoSair />} />;
}

function App() {
  useAplicarTema(useLocation().pathname);
  // Só para redesenhar as telas quando muda: quem esconde é o formatarMoeda
  useValoresOcultos();
  return (
    <AvisoProvider>
      <ErroDeTela>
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

              <Route element={<LayoutDoApp />}>
                <Route index element={<Painel />} />
                <Route path="lancamentos" element={<Lancamentos />} />
                <Route path="lancamentos/novo" element={<NovoLancamentoGeral />} />
                <Route path="contas" element={<Contas />} />
                <Route path="contas/nova" element={<NovaConta />} />
                <Route path="contas/arquivadas" element={<ContasArquivadas />} />
                <Route path="contas/:contaId" element={<ExtratoConta />} />
                <Route path="contas/:contaId/saldo-hoje" element={<CorrigirSaldo />} />
                <Route path="contas/:contaId/lancamentos/novo" element={<NovoLancamento />} />
                <Route path="contas/:contaId/transferencias/nova" element={<NovaTransferencia />} />
                <Route path="contas/:contaId/editar" element={<EditarConta />} />
                <Route
                  path="contas/:contaId/lancamentos/:lancamentoId/editar"
                  element={<EditarLancamento />}
                />
                <Route
                  path="contas/:contaId/transferencias/:transferenciaId/editar"
                  element={<EditarTransferencia />}
                />
                <Route path="recorrencias" element={<Recorrencias />} />
                <Route path="recorrencias/nova" element={<NovaRecorrencia />} />
                <Route path="recorrencias/encerradas" element={<RecorrenciasEncerradas />} />
                <Route path="recorrencias/:recorrenciaId/editar" element={<EditarRecorrencia />} />
                <Route path="posso-comprar" element={<PossoComprar />} />
                <Route path="cartoes" element={<Cartoes />} />
                <Route path="cartoes/novo" element={<NovoCartao />} />
                <Route path="cartoes/arquivados" element={<CartoesArquivados />} />
                <Route path="cartoes/:cartaoId" element={<FaturaDoCartao />} />
                <Route path="cartoes/:cartaoId/editar" element={<EditarCartao />} />
                <Route path="cartoes/:cartaoId/parceladas" element={<Parceladas />} />
                <Route path="cartoes/:cartaoId/compras/nova" element={<NovaCompra />} />
                <Route
                  path="cartoes/:cartaoId/compras/em-andamento"
                  element={<ParceladaEmAndamento />}
                />
                <Route
                  path="cartoes/:cartaoId/compras/:compraId/editar"
                  element={<EditarCompra />}
                />
                <Route path="investimentos" element={<Investimentos />} />
                <Route path="investimentos/novo" element={<NovoInvestimento />} />
                <Route path="investimentos/arquivados" element={<InvestimentosArquivados />} />
                <Route path="investimentos/:produtoId" element={<DetalheDoInvestimento />} />
                <Route path="categorias" element={<Categorias />} />
                <Route path="categorias/nova" element={<NovaCategoria />} />
                <Route path="categorias/arquivadas" element={<CategoriasArquivadas />} />
                <Route path="categorias/:categoriaId/editar" element={<EditarCategoria />} />
                <Route path="mais" element={<MaisDoApp />} />
                <Route path={TELAS.configuracoes} element={<Configuracoes />} />
                {/* O endereço antigo, de quem salvou nos favoritos */}
                <Route
                  path="alterar-senha"
                  element={<Navigate to={TELAS.configuracoes} replace />}
                />
                <Route element={<SomenteAdmin />}>
                  <Route path={TELA_ADMIN} element={<AdministracaoUsuarios />} />
                </Route>
                <Route path="*" element={<NaoEncontrada />} />
              </Route>
            </Route>
          </Routes>
        </Suspense>
      </ErroDeTela>
    </AvisoProvider>
  );
}

export default App;
