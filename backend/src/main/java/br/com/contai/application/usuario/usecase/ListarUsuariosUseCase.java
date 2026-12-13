package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lista os usuários para o ADMIN, do cadastro mais antigo para o mais recente. */
@Service
@Transactional(readOnly = true)
public class ListarUsuariosUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public ListarUsuariosUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public List<UsuarioDto> executar(Situacao situacao) {
        acessoAdmin.exigirAdmin();

        List<Usuario> usuarios =
                (situacao == null) ? usuarioRepository.listarTodos() : usuarioRepository.listarPorSituacao(situacao);
        return usuarios.stream().map(UsuarioDto::de).toList();
    }
}
