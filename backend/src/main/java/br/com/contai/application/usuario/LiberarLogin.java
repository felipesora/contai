package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.util.UUID;

/**
 * Zera o travamento por erros de senha antes dos 15 minutos (ADR 0018). Não muda a situação: não
 * confundir com DesbloquearUsuario. Liberar um login que não está travado não é erro.
 */
public class LiberarLogin {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public LiberarLogin(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioView executar(UUID idUsuario) {
        acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.liberarLogin();
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
