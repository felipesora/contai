package br.com.contai.application.usuario;

import br.com.contai.application.shared.CurrentUser;
import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.UsuarioRepository;

/**
 * Dados do usuário logado (GET /api/auth/me). Situação, papel e senha temporária vêm do banco a cada
 * chamada, nunca do token: o frontend vê na hora uma aprovação ou recusa feita pelo ADMIN. Funciona
 * para PENDENTE e RECUSADO, que precisam dela para mostrar a tela de espera ou de recusa (ADR 0018).
 */
public class BuscarUsuarioAtual {

    private final UsuarioRepository usuarioRepository;
    private final CurrentUser currentUser;

    public BuscarUsuarioAtual(UsuarioRepository usuarioRepository, CurrentUser currentUser) {
        this.usuarioRepository = usuarioRepository;
        this.currentUser = currentUser;
    }

    public UsuarioView executar() {
        return usuarioRepository
                .buscarPorId(currentUser.id())
                .map(UsuarioView::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
    }
}
