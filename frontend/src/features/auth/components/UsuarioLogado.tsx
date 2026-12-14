import { useSessao } from '@/features/auth/hooks/useSessao';
import { BotaoSair } from './BotaoSair';

export function UsuarioLogado() {
  const { data: usuario } = useSessao();

  return (
    <div className="flex items-center gap-3">
      {usuario && (
        <span className="hidden text-sm font-medium text-texto-suave sm:inline">
          {usuario.nome}
        </span>
      )}
      <BotaoSair compacto />
    </div>
  );
}
