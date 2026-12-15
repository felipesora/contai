package br.com.contai.infra.usuario.security;

import br.com.contai.application.usuario.port.CodificadorSenha;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Hash de senha com BCrypt via DelegatingPasswordEncoder (ADR 0018). O hash sai com o prefixo do
 * algoritmo ({bcrypt}...), o que permite trocar de algoritmo no futuro sem invalidar as senhas antigas.
 */
@Component
public class CodificadorSenhaBCrypt implements CodificadorSenha {

    private static final int MAXIMO_BYTES_BCRYPT = 72;

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Override
    public String codificar(String senhaPura) {
        return encoder.encode(senhaPura);
    }

    /**
     * Senha nula ou com mais de 72 bytes nunca confere: nenhuma senha cadastrada passa disso (RegrasSenha).
     * O matches do BCrypt não recusa senha longa: ele ignora o que passa de 72 bytes. Sem esta checagem,
     * uma senha cadastrada com 72 bytes, seguida de qualquer coisa, também seria aceita.
     */
    @Override
    public boolean confere(String senhaPura, String hash) {
        if (senhaPura == null || hash == null) {
            return false;
        }
        if (senhaPura.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES_BCRYPT) {
            return false;
        }
        return encoder.matches(senhaPura, hash);
    }
}
