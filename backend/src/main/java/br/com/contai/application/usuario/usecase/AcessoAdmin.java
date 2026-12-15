package br.com.contai.application.usuario.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Parte comum dos casos de uso do ADMIN. O papel é lido do banco, nunca do token (ADR 0018), e é
 * conferido aqui mesmo que o Spring Security já barre a rota. Quem não é ADMIN recebe 404, como em
 * qualquer acesso a recurso de outro usuário.
 */
@Component
class AcessoAdmin {

    private final UsuarioRepository usuarioRepository;
    private final CurrentUser currentUser;

    public AcessoAdmin(UsuarioRepository usuarioRepository, CurrentUser currentUser) {
        this.usuarioRepository = usuarioRepository;
        this.currentUser = currentUser;
    }

    /** Devolve o id do ADMIN logado; se quem chama não é um ADMIN aprovado, lança 404. */
    public UUID exigirAdmin() {
        return usuarioRepository
                .buscarPorId(currentUser.id())
                .filter(u -> u.getPapel() == Papel.ADMIN && u.getSituacao() == Situacao.APROVADO)
                .map(Usuario::getId)
                .orElseThrow(AcessoAdmin::naoEncontrado);
    }

    public Usuario buscarUsuario(UUID id) {
        return usuarioRepository.buscarPorId(id).orElseThrow(AcessoAdmin::naoEncontrado);
    }

    private static RecursoNaoEncontradoException naoEncontrado() {
        return new RecursoNaoEncontradoException("Usuário não encontrado.");
    }
}
