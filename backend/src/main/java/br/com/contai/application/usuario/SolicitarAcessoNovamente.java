package br.com.contai.application.usuario;

import br.com.contai.application.shared.CurrentUser;
import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;

/**
 * O usuário recusado pede acesso de novo (POST /api/auth/solicitar-acesso): volta de RECUSADO para
 * PENDENTE. Fora de RECUSADO, o domínio lança RegraDeNegocioException (422). Devolve a situação nova
 * para o frontend trocar de tela sem outra chamada.
 */
public class SolicitarAcessoNovamente {

    private final UsuarioRepository usuarioRepository;
    private final CurrentUser currentUser;

    public SolicitarAcessoNovamente(UsuarioRepository usuarioRepository, CurrentUser currentUser) {
        this.usuarioRepository = usuarioRepository;
        this.currentUser = currentUser;
    }

    public UsuarioView executar() {
        Usuario usuario = usuarioRepository
                .buscarPorId(currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        usuario.solicitarAcessoNovamente();
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
