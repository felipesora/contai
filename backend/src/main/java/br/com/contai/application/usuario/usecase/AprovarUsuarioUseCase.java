package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** PENDENTE → APROVADO, registrando quem aprovou e quando. Fora de PENDENTE, o domínio lança 422. */
@Service
@Transactional
public class AprovarUsuarioUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;
    private final Clock clock;

    public AprovarUsuarioUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
        this.clock = clock;
    }

    public UsuarioDto executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.aprovar(idAdmin, clock);
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
