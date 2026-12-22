import { Card } from '@/components/ui/Card';
import { Selo } from '@/components/ui/Selo';
import type { UsuarioAdmin } from '@/features/admin/api/admin';
import { ACOES, type AcaoAdmin } from '@/features/admin/lib/acoesUsuario';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';
import { SeloSituacao } from './SeloSituacao';

type Props = {
  usuario: UsuarioAdmin;
  acoes: AcaoAdmin[];
  ocupado: boolean;
  aoEscolherAcao: (acao: AcaoAdmin) => void;
};

export function CartaoUsuario({ usuario, acoes, ocupado, aoEscolherAcao }: Props) {
  return (
    <Card
      como="li"
      className="flex flex-col gap-4 p-4 sm:flex-row sm:items-center sm:justify-between"
    >
      <div className="min-w-0 space-y-1">
        <div className="flex flex-wrap items-center gap-2">
          <p className="font-semibold">{usuario.nome}</p>
          <SeloSituacao situacao={usuario.situacao} />
          {usuario.papel === 'ADMIN' && <Selo tom="marca">Admin</Selo>}
          {usuario.loginTravado && <Selo tom="alerta">Login travado</Selo>}
          {usuario.senhaTemporaria && <Selo tom="neutro">Senha temporária</Selo>}
        </div>
        <p className="text-sm break-all text-texto-suave">{usuario.email}</p>
        <p className="text-xs text-texto-suave">Cadastro em {formatarData(usuario.criadoEm)}</p>
      </div>

      <div className="flex flex-wrap gap-2" aria-label={`Ações para ${usuario.nome}`} role="group">
        {acoes.map((acao) => (
          <button
            key={acao}
            type="button"
            disabled={ocupado}
            onClick={() => aoEscolherAcao(acao)}
            className={`${acao === 'aprovar' ? LINK_PRIMARIO : LINK_SECUNDARIO} disabled:opacity-60`}
          >
            {ACOES[acao].rotulo}
          </button>
        ))}
      </div>
    </Card>
  );
}
