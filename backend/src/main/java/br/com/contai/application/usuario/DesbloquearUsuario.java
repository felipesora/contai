package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.util.UUID;

/**
 * BLOQUEADO → APROVADO, se já tinha sido aprovado; senão → PENDENTE, para não pular a aprovação
 * (ADR 0018). As sessões revogadas no bloqueio não voltam: a pessoa entra de novo.
 * Não confundir com LiberarLogin, que zera o travamento por erros de senha.
 */
public class DesbloquearUsuario {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public DesbloquearUsuario(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioView executar(UUID idUsuario) {
        acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.desbloquear();
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
