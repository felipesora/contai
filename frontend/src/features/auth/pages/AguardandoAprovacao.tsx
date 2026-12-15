import { Botao } from '@/components/ui/Botao';
import { BotaoSair } from '@/features/auth/components/BotaoSair';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';
import { useSessao } from '@/features/auth/hooks/useSessao';

export function AguardandoAprovacao() {
  const { data: usuario, refetch, isFetching } = useSessao();

  return (
    <LayoutAuth titulo="Aguardando aprovação" subtitulo="Recebemos o seu cadastro.">
      <p className="leading-relaxed text-texto-suave">
        Antes de liberar o acesso, o administrador vai confirmar com você, por fora do sistema, que
        foi você quem criou a conta
        {usuario && (
          <>
            {' '}
            <strong className="font-semibold break-all text-texto">{usuario.email}</strong>
          </>
        )}
        .
      </p>
      <div className="space-y-3">
        <Botao onClick={() => refetch()} carregando={isFetching} textoCarregando="Verificando…">
          Verificar de novo
        </Botao>
        <BotaoSair />
      </div>
    </LayoutAuth>
  );
}
