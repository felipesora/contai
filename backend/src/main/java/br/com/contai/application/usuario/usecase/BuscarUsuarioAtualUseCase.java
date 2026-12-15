package br.com.contai.application.usuario.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dados do usuário logado (GET /api/auth/me). Situação, papel e senha temporária vêm do banco a cada
 * chamada, nunca do token: o frontend vê na hora uma aprovação ou recusa feita pelo ADMIN. Funciona
 * para PENDENTE e RECUSADO, que precisam dela para mostrar a tela de espera ou de recusa (ADR 0018).
 */
@Service
@Transactional(readOnly = true)
public class BuscarUsuarioAtualUseCase {

    private final UsuarioRepository usuarioRepository;
    private final CurrentUser currentUser;

    public BuscarUsuarioAtualUseCase(UsuarioRepository usuarioRepository, CurrentUser currentUser) {
        this.usuarioRepository = usuarioRepository;
        this.currentUser = currentUser;
    }

    public UsuarioDto executar() {
        return usuarioRepository
                .buscarPorId(currentUser.id())
                .map(UsuarioDto::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));
    }
}
