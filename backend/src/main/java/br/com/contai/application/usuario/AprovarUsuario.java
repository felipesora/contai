package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.time.Clock;
import java.util.UUID;

/** PENDENTE → APROVADO, registrando quem aprovou e quando. Fora de PENDENTE, o domínio lança 422. */
public class AprovarUsuario {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;
    private final Clock clock;

    public AprovarUsuario(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
        this.clock = clock;
    }

    public UsuarioView executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.aprovar(idAdmin, clock);
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
