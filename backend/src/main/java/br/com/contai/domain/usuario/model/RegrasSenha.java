package br.com.contai.domain.usuario.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.nio.charset.StandardCharsets;

public class RegrasSenha {

    private static final int MINIMO_CARACTERES = 10;
    private static final int MAXIMO_BYTES = 72; // limite do BCrypt

    private RegrasSenha() {}

    public static void validar(String senha) {
        if (senha == null) {
            throw new RegraDeNegocioException("A senha é obrigatória.");
        }

        int caracteres = senha.codePointCount(0, senha.length());
        if (caracteres < MINIMO_CARACTERES) {
            throw new RegraDeNegocioException("A senha precisa ter no mínimo 10 caracteres.");
        }

        int bytes = senha.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MAXIMO_BYTES) {
            throw new RegraDeNegocioException("A senha pode ter no máximo 72 bytes. Use uma senha mais curta.");
        }
    }
}
