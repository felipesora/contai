package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Zera o travamento por erros de senha antes dos 15 minutos (ADR 0018). Não muda a situação: não
 * confundir com DesbloquearUsuarioUseCase. Liberar um login que não está travado não é erro.
 */
@Service
@Transactional
public class LiberarLoginUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public LiberarLoginUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioDto executar(UUID idUsuario) {
        acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.liberarLogin();
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
