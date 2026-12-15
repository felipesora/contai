package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** PENDENTE → RECUSADO. O ADMIN não pode recusar a si mesmo; as duas regras ficam no domínio (422). */
@Service
@Transactional
public class RecusarUsuarioUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public RecusarUsuarioUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioDto executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.recusar(idAdmin);
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
