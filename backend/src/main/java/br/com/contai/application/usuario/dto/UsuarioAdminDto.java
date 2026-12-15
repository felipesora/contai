package br.com.contai.application.usuario.dto;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Um usuário na lista do ADMIN: os campos do {@link UsuarioDto} mais {@code loginTravado}. Fica separado
 * porque o UsuarioDto também sai pelas rotas de /api/auth, e o travamento só interessa ao ADMIN, que é
 * quem pode destravar. Expõe só se está travado agora, não o contador de erros nem o horário.
 */
public record UsuarioAdminDto(
        UUID id,
        String nome,
        String email,
        Papel papel,
        Situacao situacao,
        boolean senhaTemporaria,
        Instant criadoEm,
        boolean loginTravado) {

    /** Trava vencida conta como destravada: é o mesmo critério do login. */
    public static UsuarioAdminDto de(Usuario usuario, Clock clock) {
        return new UsuarioAdminDto(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPapel(),
                usuario.getSituacao(),
                usuario.isSenhaTemporaria(),
                usuario.getCriadoEm(),
                usuario.estaTravado(clock));
    }
}
