package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioAdminDto;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista os usuários para o ADMIN, do cadastro mais antigo para o mais recente, dizendo quem está com o
 * login travado por erros de senha (para a tela mostrar "Destravar login" só quando faz sentido).
 */
@Service
@Transactional(readOnly = true)
public class ListarUsuariosUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;
    private final Clock clock;

    public ListarUsuariosUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
        this.clock = clock;
    }

    public List<UsuarioAdminDto> executar(Situacao situacao) {
        acessoAdmin.exigirAdmin();

        List<Usuario> usuarios =
                (situacao == null) ? usuarioRepository.listarTodos() : usuarioRepository.listarPorSituacao(situacao);
        return usuarios.stream().map(u -> UsuarioAdminDto.de(u, clock)).toList();
    }
}
