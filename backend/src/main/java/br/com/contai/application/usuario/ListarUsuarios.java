package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.util.List;

/** Lista os usuários para o ADMIN, do cadastro mais antigo para o mais recente. */
public class ListarUsuarios {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public ListarUsuarios(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public List<UsuarioView> executar(Situacao situacao) {
        acessoAdmin.exigirAdmin();

        List<Usuario> usuarios =
                (situacao == null) ? usuarioRepository.listarTodos() : usuarioRepository.listarPorSituacao(situacao);
        return usuarios.stream().map(UsuarioView::de).toList();
    }
}
