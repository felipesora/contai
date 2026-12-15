import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Alerta } from '@/components/ui/Alerta';
import { Carregando } from '@/components/ui/Carregando';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { TituloPagina } from '@/components/ui/TituloPagina';
import type { UsuarioAdmin } from '@/features/admin/api/admin';
import { CartaoUsuario } from '@/features/admin/components/CartaoUsuario';
import { DialogoSenhaTemporaria } from '@/features/admin/components/DialogoSenhaTemporaria';
import { FiltroSituacao } from '@/features/admin/components/FiltroSituacao';
import { useAcaoAdmin, useUsuariosAdmin } from '@/features/admin/hooks/useUsuariosAdmin';
import {
  ACOES,
  acoesDisponiveis,
  lerFiltro,
  type AcaoAdmin,
} from '@/features/admin/lib/acoesUsuario';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { mensagemErro } from '@/lib/errosApi';

type AcaoEscolhida = { usuario: UsuarioAdmin; acao: AcaoAdmin };

export function AdministracaoUsuarios() {
  const [parametros, setParametros] = useSearchParams();
  const filtro = lerFiltro(parametros.get('situacao'));
  const { data: admin } = useSessao();
  const usuarios = useUsuariosAdmin(filtro.valor);
  const acao = useAcaoAdmin();
  const [aConfirmar, setAConfirmar] = useState<AcaoEscolhida | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);
  const [senhaGerada, setSenhaGerada] = useState<{ nome: string; senha: string } | null>(null);

  function executar({ usuario, acao: escolhida }: AcaoEscolhida) {
    acao.mutate(
      { idUsuario: usuario.id, acao: escolhida },
      {
        onSuccess: (senha) => {
          setSucesso(ACOES[escolhida].sucesso(usuario));
          if (senha) setSenhaGerada({ nome: usuario.nome, senha });
          setAConfirmar(null);
        },
      },
    );
  }

  // A senha não deve ficar guardada depois de mostrada: some do estado e da mutation.
  function fecharSenhaGerada() {
    setSenhaGerada(null);
    acao.reset();
  }

  function escolherAcao(escolhida: AcaoEscolhida) {
    setSucesso(null);
    acao.reset();
    if (ACOES[escolhida.acao].confirmacao) setAConfirmar(escolhida);
    else executar(escolhida);
  }

  function cancelarConfirmacao() {
    acao.reset();
    setAConfirmar(null);
  }

  const confirmacao = aConfirmar && ACOES[aConfirmar.acao].confirmacao;

  return (
    <section className="space-y-6">
      <TituloPagina titulo="Administração" />
      <header className="space-y-1">
        <h1 className="text-2xl font-bold">Administração</h1>
        <p className="text-texto-suave">Cadastros e acesso dos usuários.</p>
      </header>

      <FiltroSituacao
        valor={filtro.valor}
        aoMudar={(valor) => {
          setSucesso(null);
          setParametros({ situacao: valor });
        }}
      />

      {sucesso && <Alerta tipo="sucesso">{sucesso}</Alerta>}
      {acao.isError && !aConfirmar && <Alerta tipo="erro">{mensagemErro(acao.error)}</Alerta>}

      {usuarios.isPending && <Carregando texto="Carregando usuários…" />}

      {usuarios.isError && (
        <div role="alert" className="space-y-2 rounded-campo bg-erro-fundo p-4 text-erro">
          <p>Não foi possível carregar os usuários: {mensagemErro(usuarios.error)}</p>
          <button
            type="button"
            className="font-semibold underline"
            onClick={() => usuarios.refetch()}
          >
            Tentar de novo
          </button>
        </div>
      )}

      {usuarios.isSuccess && usuarios.data.length === 0 && (
        <p className="rounded-2xl border border-dashed border-borda p-8 text-center text-texto-suave">
          {filtro.vazio}
        </p>
      )}

      {usuarios.isSuccess && usuarios.data.length > 0 && admin && (
        <ul className="space-y-3">
          {usuarios.data.map((usuario) => (
            <CartaoUsuario
              key={usuario.id}
              usuario={usuario}
              acoes={acoesDisponiveis(usuario, admin.id)}
              ocupado={acao.isPending && acao.variables.idUsuario === usuario.id}
              aoEscolherAcao={(escolhida) => escolherAcao({ usuario, acao: escolhida })}
            />
          ))}
        </ul>
      )}

      {aConfirmar && confirmacao && (
        <DialogoConfirmacao
          titulo={confirmacao.titulo}
          textoConfirmar={confirmacao.botao}
          perigo={confirmacao.perigo}
          confirmando={acao.isPending}
          erro={acao.isError ? mensagemErro(acao.error) : undefined}
          aoConfirmar={() => executar(aConfirmar)}
          aoCancelar={cancelarConfirmacao}
        >
          {confirmacao.texto(aConfirmar.usuario)}
        </DialogoConfirmacao>
      )}

      {senhaGerada && (
        <DialogoSenhaTemporaria
          nome={senhaGerada.nome}
          senha={senhaGerada.senha}
          aoFechar={fecharSenhaGerada}
        />
      )}
    </section>
  );
}
