package br.com.contai.infra.usuario.security;

import br.com.contai.application.usuario.port.EmissorAccessToken;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.infra.usuario.config.JwtProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * Access token JWT assinado com HS256 e a chave do JWT_SECRET (ADR 0018). Claims: sub (id do usuário),
 * iat, exp (15 minutos) e ver (versaoToken). O papel não vai no token: o filtro lê do banco a cada
 * requisição. Nada sensível vai nas claims: qualquer um decodifica o Base64 e lê.
 */
@Component
public class EmissorAccessTokenJwt implements EmissorAccessToken {

    /**
     * Nome da claim com a versaoToken do usuário. Curto como as claims padrão (sub, iat, exp), porque o
     * token viaja em toda requisição; o filtro compara com o versao_token do banco (ADR 0018).
     */
    public static final String CLAIM_VERSAO_TOKEN = "ver";

    static final Duration VALIDADE = Duration.ofMinutes(15);

    private final JwtEncoder encoder;
    private final Clock clock;

    EmissorAccessTokenJwt(JwtProperties propriedades, Clock clock) {
        SecretKey chave = new SecretKeySpec(propriedades.chaveEmBytes(), "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(chave).build();
        this.clock = clock;
    }

    @Override
    public String emitir(Usuario usuario) {
        Instant agora = Instant.now(clock);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.getId().toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(VALIDADE))
                .claim(CLAIM_VERSAO_TOKEN, usuario.getVersaoToken())
                .build();
        // Sem o cabeçalho explícito, o encoder assume RS256 e não encontra chave para assinar
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
    }
}
