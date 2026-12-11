package br.com.contai.infra.usuario.config;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chave do HS256 que assina o access token (ADR 0018), lida de JWT_SECRET em Base64.
 *
 * <p>A validação fica no construtor: se a chave faltar ou for curta, a aplicação não sobe, em vez de
 * subir e emitir tokens fáceis de forjar. As mensagens nunca incluem o valor da chave.
 */
@ConfigurationProperties(prefix = "contai.jwt")
public record JwtProperties(String secret) {

    private static final int MINIMO_BYTES = 32; // HS256 exige chave de pelo menos 256 bits

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET não definido.");
        }
        byte[] chave;
        try {
            chave = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT_SECRET não está em Base64.");
        }
        if (chave.length < MINIMO_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET precisa ter pelo menos 32 bytes. Gere com: openssl rand -base64 48");
        }
    }

    /** A chave em bytes, pronta para virar SecretKey no emissor. */
    public byte[] chaveEmBytes() {
        return Base64.getDecoder().decode(secret.trim());
    }

    /** Um record imprime todos os campos no toString: sem isto, a chave apareceria em logs. */
    @Override
    public String toString() {
        return "JwtProperties[secret=***]";
    }
}
