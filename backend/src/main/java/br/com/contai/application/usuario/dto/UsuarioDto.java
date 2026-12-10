package br.com.contai.application.usuario.dto;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Instant;
import java.util.UUID;

/** O que os casos de uso devolvem de um usuário: nunca o hash da senha nem os dados de travamento. */
public record UsuarioDto(
        UUID id, String nome, String email, Papel papel, Situacao situacao, boolean senhaTemporaria, Instant criadoEm) {

    public static UsuarioDto de(Usuario usuario) {
        return new UsuarioDto(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getPapel(),
                usuario.getSituacao(),
                usuario.isSenhaTemporaria(),
                usuario.getCriadoEm());
    }
}
