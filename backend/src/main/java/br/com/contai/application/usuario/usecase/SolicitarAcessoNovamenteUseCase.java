package br.com.contai.application.usuario.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * O usuário recusado pede acesso de novo (POST /api/auth/solicitar-acesso): volta de RECUSADO para
 * PENDENTE. Fora de RECUSADO, o domínio lança RegraDeNegocioException (422). Devolve a situação nova
 * para o frontend trocar de tela sem outra chamada.
 */
@Service
@Transactional
public class SolicitarAcessoNovamenteUseCase {

    private final UsuarioRepository usuarioRepository;
    private final CurrentUser currentUser;

    public SolicitarAcessoNovamenteUseCase(UsuarioRepository usuarioRepository, CurrentUser currentUser) {
        this.usuarioRepository = usuarioRepository;
        this.currentUser = currentUser;
    }

    public UsuarioDto executar() {
        Usuario usuario = usuarioRepository
                .buscarPorId(currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        usuario.solicitarAcessoNovamente();
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
