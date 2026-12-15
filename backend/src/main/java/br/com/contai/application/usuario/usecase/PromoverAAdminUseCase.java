package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usuário APROVADO → ADMIN. Serve para a conta pessoal assumir a administração e o ADMIN inicial
 * ser bloqueado depois, como um root descartável. Quem já é ADMIN ou não está aprovado recebe 422
 * (regra no domínio). Não mexe na versaoToken nem nos refresh tokens: o papel é lido do banco a cada
 * requisição, então o promovido vira ADMIN na sessão que já está aberta.
 */
@Service
@Transactional
public class PromoverAAdminUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public PromoverAAdminUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioDto executar(UUID idUsuario) {
        acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.promoverAAdmin();
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
