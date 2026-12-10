package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Papel;
import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import java.time.Instant;
import java.util.UUID;

public record UsuarioView(
        UUID id, String nome, String email, Papel papel, Situacao situacao, boolean senhaTemporaria, Instant criadoEm) {

    public static UsuarioView de(Usuario usuario) {
        return new UsuarioView(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPapel(),
                usuario.getSituacao(),
                usuario.isSenhaTemporaria(),
                usuario.getCriadoEm());
    }
}
