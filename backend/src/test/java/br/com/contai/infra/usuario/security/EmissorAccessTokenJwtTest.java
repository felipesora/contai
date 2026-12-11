package br.com.contai.infra.usuario.security;

import static br.com.contai.infra.usuario.security.EmissorAccessTokenJwt.CLAIM_VERSAO_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.infra.shared.config.RelogioConfig;
import br.com.contai.infra.usuario.config.JwtProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Confere os tokens com o NimbusJwtDecoder e a mesma chave, como o filtro vai fazer. O decoder valida o exp
 * contra o relógio real (com 60 s de folga), por isso os relógios dos testes partem do "agora" de verdade.
 */
class EmissorAccessTokenJwtTest {

    private static final JwtProperties PROPRIEDADES = propriedadesCom(48, (byte) 7);

    // Instante de agora com milissegundos, para mostrar que o JWT guarda só segundos inteiros
    private final Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusMillis(789);
    private final EmissorAccessTokenJwt emissor =
            new EmissorAccessTokenJwt(PROPRIEDADES, Clock.fixed(agora, ZoneOffset.UTC));
    private final JwtDecoder decoder = decoderCom(PROPRIEDADES);

    private static JwtProperties propriedadesCom(int tamanho, byte valor) {
        byte[] chave = new byte[tamanho];
        Arrays.fill(chave, valor);
        return new JwtProperties(Base64.getEncoder().encodeToString(chave));
    }

    private static JwtDecoder decoderCom(JwtProperties propriedades) {
        var chave = new SecretKeySpec(propriedades.chaveEmBytes(), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(chave)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    private static Usuario ana() {
        return Usuario.cadastrar("Ana Souza", "ana@exemplo.com", "{bcrypt}hash", Clock.systemUTC());
    }

    private static String parte(String token, int indice) {
        return new String(Base64.getUrlDecoder().decode(token.split("\\.")[indice]), StandardCharsets.UTF_8);
    }

    @Nested
    class Formato {

        @Test
        void temTresPartesEOCabecalhoDizHs256() {
            String token = emissor.emitir(ana());

            assertThat(token.split("\\.")).hasSize(3);
            assertThat(parte(token, 0)).contains("\"alg\":\"HS256\"");
        }

        @Test
        void soLevaSubIatExpEVer() {
            // Nada de papel, e-mail ou nome: qualquer um decodifica o Base64 e lê as claims
            Usuario ana = ana();
            String token = emissor.emitir(ana);

            assertThat(decoder.decode(token).getClaims()).containsOnlyKeys("sub", "iat", "exp", "ver");
            assertThat(parte(token, 1))
                    .doesNotContain("ana@exemplo.com")
                    .doesNotContain("Ana Souza")
                    .doesNotContain("USUARIO");
        }
    }

    @Nested
    class Claims {

        @Test
        void subEOIdDoUsuario() {
            Usuario ana = ana();

            assertThat(decoder.decode(emissor.emitir(ana)).getSubject())
                    .isEqualTo(ana.getId().toString());
        }

        @Test
        void iatEOAgoraEExpEQuinzeMinutosDepoisEmSegundosInteiros() {
            Jwt jwt = decoder.decode(emissor.emitir(ana()));

            Instant agoraSemMilissegundos = agora.truncatedTo(ChronoUnit.SECONDS);
            assertThat(jwt.getIssuedAt()).isEqualTo(agoraSemMilissegundos);
            assertThat(jwt.getExpiresAt()).isEqualTo(agoraSemMilissegundos.plus(Duration.ofMinutes(15)));
            assertThat(EmissorAccessTokenJwt.VALIDADE).isEqualTo(Duration.ofMinutes(15));
        }

        @Test
        void verEAVersaoTokenDoUsuario() {
            Usuario ana = ana();

            assertThat(versaoDo(emissor.emitir(ana))).isZero();
        }

        @Test
        void verMudaQuandoOUsuarioTrocaASenha() {
            // O botão de emergência: o token antigo fica com ver=0 e o filtro passa a exigir 1
            Usuario ana = ana();
            String antes = emissor.emitir(ana);

            ana.trocarSenha("{bcrypt}novo");
            String depois = emissor.emitir(ana);

            assertThat(versaoDo(antes)).isZero();
            assertThat(versaoDo(depois)).isEqualTo(1);
        }

        @Test
        void oNomeDaClaimEOQueOAdr0018Define() {
            assertThat(CLAIM_VERSAO_TOKEN).isEqualTo("ver");
        }

        private long versaoDo(String token) {
            // O JSON não tem int: os números voltam como Long
            return ((Number) decoder.decode(token).getClaim(CLAIM_VERSAO_TOKEN)).longValue();
        }
    }

    @Nested
    class Recusa {

        @Test
        void tokenAssinadoComOutraChave() {
            var outroEmissor = new EmissorAccessTokenJwt(propriedadesCom(48, (byte) 8), Clock.systemUTC());

            String tokenForjado = outroEmissor.emitir(ana());

            assertThatThrownBy(() -> decoder.decode(tokenForjado)).isInstanceOf(BadJwtException.class);
        }

        @Test
        void tokenComAsClaimsAlteradas() {
            // Troca o ver de 0 para 5 sem refazer a assinatura: é o que um atacante sem a chave conseguiria
            String[] partes = emissor.emitir(ana()).split("\\.");
            String claimsAlteradas = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8)
                    .replace("\"ver\":0", "\"ver\":5");
            assertThat(claimsAlteradas).contains("\"ver\":5");
            String adulterado = partes[0]
                    + "."
                    + Base64.getUrlEncoder()
                            .withoutPadding()
                            .encodeToString(claimsAlteradas.getBytes(StandardCharsets.UTF_8))
                    + "."
                    + partes[2];

            assertThatThrownBy(() -> decoder.decode(adulterado)).isInstanceOf(BadJwtException.class);
        }

        @Test
        void tokenVencido() {
            // 20 minutos atrás: passou dos 15 de validade e dos 60 s de folga do decoder
            Instant vinteMinutosAtras = Instant.now().minus(Duration.ofMinutes(20));
            var emissorNoPassado =
                    new EmissorAccessTokenJwt(PROPRIEDADES, Clock.fixed(vinteMinutosAtras, ZoneOffset.UTC));

            String vencido = emissorNoPassado.emitir(ana());

            assertThatThrownBy(() -> decoder.decode(vencido))
                    .isInstanceOf(BadJwtException.class)
                    .hasMessageContaining("expired");
        }
    }

    /** Monta só o necessário do Spring: o Clock do RelogioConfig, o JwtProperties e o emissor. */
    @Nested
    class NoSpring {

        @Configuration(proxyBeanMethods = false)
        @EnableConfigurationProperties(JwtProperties.class)
        static class Propriedades {}

        private final ApplicationContextRunner contexto = new ApplicationContextRunner()
                .withUserConfiguration(RelogioConfig.class, Propriedades.class)
                .withBean(EmissorAccessTokenJwt.class);

        @Test
        void oEmissorRecebeOClockEAChaveDoSpring() {
            String secret = Base64.getEncoder().encodeToString(new byte[48]);

            contexto.withPropertyValues("contai.jwt.secret=" + secret).run(ctx -> {
                assertThat(ctx).hasNotFailed().hasSingleBean(EmissorAccessTokenJwt.class);
                assertThat(ctx.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);

                String token = ctx.getBean(EmissorAccessTokenJwt.class).emitir(ana());
                Jwt jwt = decoderCom(ctx.getBean(JwtProperties.class)).decode(token);
                assertThat(jwt.getIssuedAt()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
            });
        }

        @Test
        void semJwtSecretOContextoNaoSobe() {
            contexto.run(
                    ctx -> assertThat(ctx).hasFailed().getFailure().rootCause().hasMessage("JWT_SECRET não definido."));
        }
    }
}
