import { Alerta } from '@/components/ui/Alerta';
import { Botao } from '@/components/ui/Botao';
import { BotaoSair } from '@/features/auth/components/BotaoSair';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';
import { useSolicitarAcesso } from '@/features/auth/hooks/useAuth';
import { mensagemErro } from '@/lib/errosApi';

export function AcessoRecusado() {
  const solicitar = useSolicitarAcesso();

  return (
    <LayoutAuth titulo="Acesso recusado" subtitulo="Seu pedido de acesso não foi aprovado.">
      {solicitar.isError && <Alerta tipo="erro">{mensagemErro(solicitar.error)}</Alerta>}
      <p className="leading-relaxed text-texto-suave">
        Se você acha que houve um engano, peça acesso de novo. O administrador vai analisar o pedido
        outra vez.
      </p>
      <div className="space-y-3">
        <Botao
          onClick={() => solicitar.mutate()}
          carregando={solicitar.isPending}
          textoCarregando="Enviando pedido…"
        >
          Pedir acesso de novo
        </Botao>
        <BotaoSair />
      </div>
    </LayoutAuth>
  );
}
