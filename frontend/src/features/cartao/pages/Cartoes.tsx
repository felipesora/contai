import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { DialogosDoCartao, type Dialogo } from '@/features/cartao/components/DialogosDoCartao';
import { ItemCartao } from '@/features/cartao/components/ItemCartao';
import { SemConta } from '@/features/cartao/components/SemConta';
import { contasQuePagam } from '@/features/cartao/lib/contasDoCartao';
import { useCartoes } from '@/hooks/useCartoes';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';

export function Cartoes() {
  const cartoes = useCartoes();
  const contas = useContas();
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);

  // As contas só decidem qual vazio mostrar: com cartões, o erro delas não atrapalha a lista
  const vazia = cartoes.isSuccess && cartoes.data.length === 0;
  const consultaComErro = cartoes.isError ? cartoes : vazia && contas.isError ? contas : null;
  const carregando = !consultaComErro && (cartoes.isPending || (vazia && contas.isPending));
  const semConta = contas.isSuccess && contasQuePagam(contas.data).length === 0;

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Cartões"
        subtitulo="Quanto já tem em cada fatura."
        acoes={
          <>
            <Link to="/cartoes/novo" className={LINK_PRIMARIO}>
              Novo cartão
            </Link>
            <Link to="/cartoes/arquivados" className={LINK_SECUNDARIO}>
              Cartões arquivados
            </Link>
          </>
        }
      />

      {carregando && <Carregando texto="Carregando cartões…" />}

      {consultaComErro && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os cartões: ${mensagemErro(consultaComErro.error)}`}
          aoTentarDeNovo={() => consultaComErro.refetch()}
        />
      )}

      {vazia && semConta && <SemConta soInvestimento={contas.data.length > 0} />}
      {vazia && contas.isSuccess && !semConta && (
        <Vazio>
          <p>Você ainda não tem cartões.</p>
          <LinkTexto to="/cartoes/novo" className="mt-2 inline-block">
            Cadastrar o primeiro cartão
          </LinkTexto>
        </Vazio>
      )}

      {cartoes.isSuccess && cartoes.data.length > 0 && (
        <ul aria-label="Cartões" className="space-y-3">
          {cartoes.data.map((cartao) => (
            <ItemCartao
              key={cartao.id}
              cartao={cartao}
              aoArquivar={() => setDialogo({ acao: 'arquivar', cartao })}
              aoExcluir={() => setDialogo({ acao: 'excluir', cartao })}
            />
          ))}
        </ul>
      )}

      {dialogo && (
        <DialogosDoCartao
          key={dialogo.cartao.id}
          dialogo={dialogo}
          aoTrocar={setDialogo}
          aoFechar={() => setDialogo(null)}
        />
      )}
    </section>
  );
}
