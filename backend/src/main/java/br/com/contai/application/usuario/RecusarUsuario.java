package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.util.UUID;

/** PENDENTE → RECUSADO. O ADMIN não pode recusar a si mesmo; as duas regras ficam no domínio (422). */
public class RecusarUsuario {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public RecusarUsuario(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioView executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.recusar(idAdmin);
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
