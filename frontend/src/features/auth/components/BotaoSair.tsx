import { Botao } from '@/components/ui/Botao';
import { useSair } from '@/features/auth/hooks/useAuth';

type Props = { compacto?: boolean };

// Se o logout falhar, a sessão continua no servidor: avisa em vez de fingir que saiu.
export function BotaoSair({ compacto = false }: Props) {
  const sair = useSair();

  return (
    <div className={compacto ? 'flex items-center gap-2' : 'space-y-2'}>
      <Botao
        variante="secundario"
        carregando={sair.isPending}
        textoCarregando="Saindo…"
        onClick={() => sair.mutate()}
        className={compacto ? 'h-9 w-auto px-4 text-sm' : ''}
      >
        Sair
      </Botao>
      {sair.isError && (
        <p role="alert" className="text-sm text-erro">
          Não foi possível sair. Tente de novo.
        </p>
      )}
    </div>
  );
}
