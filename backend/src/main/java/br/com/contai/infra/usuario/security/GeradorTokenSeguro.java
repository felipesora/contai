package br.com.contai.infra.usuario.security;

import br.com.contai.application.usuario.port.GeradorTokenAleatorio;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

/**
 * 256 bits de SecureRandom em Base64 URL-safe sem padding: 43 caracteres de [A-Za-z0-9_-], seguros para
 * cookie e URL. Usado no refresh token e na senha temporária.
 */
@Component
public class GeradorTokenSeguro implements GeradorTokenAleatorio {

    private static final int BYTES = 32; // 256 bits (ADR 0018)

    // Thread-safe: uma instância para a aplicação toda. Não usar getInstanceStrong(): no Linux pode travar
    // esperando entropia.
    private final SecureRandom random = new SecureRandom();

    private final Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();

    @Override
    public String gerar() {
        byte[] bytes = new byte[BYTES];
        random.nextBytes(bytes);
        return base64.encodeToString(bytes);
    }
}
