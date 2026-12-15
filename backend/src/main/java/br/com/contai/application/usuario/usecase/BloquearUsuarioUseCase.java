package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Qualquer situação → BLOQUEADO (ADR 0018). O bloqueado perde o acesso na hora: bloquear incrementa
 * a versaoToken (o access token atual deixa de valer) e todos os refresh tokens são revogados.
 * O ADMIN não pode bloquear a si mesmo (regra no domínio, 422).
 */
@Service
@Transactional
public class BloquearUsuarioUseCase {

    private final UsuarioRepository usuarioRepository;
    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final AcessoAdmin acessoAdmin;
    private final Clock clock;

    public BloquearUsuarioUseCase(
            UsuarioRepository usuarioRepository,
            TokenRenovacaoRepository tokenRenovacaoRepository,
            AcessoAdmin acessoAdmin,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.acessoAdmin = acessoAdmin;
        this.clock = clock;
    }

    public UsuarioDto executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.bloquear(idAdmin); // versaoToken + 1
        tokenRenovacaoRepository.revogarTodosDoUsuario(usuario.getId(), Instant.now(clock));
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
