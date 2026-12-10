package br.com.contai.application.usuario.dto;

/**
 * Resultado de abrir ou renovar uma sessão. O refreshToken é o valor puro, que vai para o cookie;
 * no banco fica só o hash dele.
 */
public record SessaoDto(String accessToken, String refreshToken, UsuarioDto usuario) {

    /** Não imprime os tokens: um log descuidado não pode virar um vazamento de sessão. */
    @Override
    public String toString() {
        return "SessaoDto[usuario=" + usuario.id() + "]";
    }
}
