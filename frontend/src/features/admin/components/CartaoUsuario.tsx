import type { UsuarioAdmin } from '@/features/admin/api/admin';
import { ACOES, type AcaoAdmin } from '@/features/admin/lib/acoesUsuario';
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
    <li className="flex flex-col gap-4 rounded-2xl border border-borda bg-superficie p-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="min-w-0 space-y-1">
        <div className="flex flex-wrap items-center gap-2">
          <p className="font-semibold">{usuario.nome}</p>
          <SeloSituacao situacao={usuario.situacao} />
          {usuario.papel === 'ADMIN' && (
            <span className="rounded-full bg-marca-fundo px-2.5 py-0.5 text-xs font-semibold text-marca">
              Admin
            </span>
          )}
          {usuario.loginTravado && (
            <span className="rounded-full bg-alerta-fundo px-2.5 py-0.5 text-xs font-semibold text-alerta">
              Login travado
            </span>
          )}
          {usuario.senhaTemporaria && (
            <span className="rounded-full bg-fundo px-2.5 py-0.5 text-xs font-semibold text-texto-suave">
              Senha temporária
            </span>
          )}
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
            className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition-colors disabled:opacity-60 ${
              acao === 'aprovar'
                ? 'bg-botao text-white hover:bg-botao-escuro'
                : 'border border-borda text-texto hover:bg-fundo'
            }`}
          >
            {ACOES[acao].rotulo}
          </button>
        ))}
      </div>
    </li>
  );
}
