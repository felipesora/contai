package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * BLOQUEADO → APROVADO, se já tinha sido aprovado; senão → PENDENTE, para não pular a aprovação
 * (ADR 0018). As sessões revogadas no bloqueio não voltam: a pessoa entra de novo.
 * Não confundir com LiberarLoginUseCase, que zera o travamento por erros de senha.
 */
@Service
@Transactional
public class DesbloquearUsuarioUseCase {

    private final UsuarioRepository usuarioRepository;
    private final AcessoAdmin acessoAdmin;

    public DesbloquearUsuarioUseCase(UsuarioRepository usuarioRepository, AcessoAdmin acessoAdmin) {
        this.usuarioRepository = usuarioRepository;
        this.acessoAdmin = acessoAdmin;
    }

    public UsuarioDto executar(UUID idUsuario) {
        acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        usuario.desbloquear();
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
