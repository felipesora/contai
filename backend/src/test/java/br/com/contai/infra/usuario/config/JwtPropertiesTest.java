package br.com.contai.infra.usuario.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class JwtPropertiesTest {

    /** Base64 de 'tamanho' bytes; o conteúdo não importa, só o tamanho. */
    private static String chaveBase64(int tamanho) {
        return Base64.getEncoder().encodeToString(new byte[tamanho]);
    }

    @Nested
    class Validacao {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void recusaChaveAusente(String secret) {
            assertThatThrownBy(() -> new JwtProperties(secret))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("JWT_SECRET não definido.");
        }

        @Test
        void recusaChaveQueNaoEBase64() {
            assertThatThrownBy(() -> new JwtProperties("isto não é base64!"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("JWT_SECRET não está em Base64.");
        }

        @Test
        void recusaChaveComMenosDe32Bytes() {
            assertThatThrownBy(() -> new JwtProperties(chaveBase64(31)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("pelo menos 32 bytes");
        }

        @Test
        void aceitaChaveComExatamente32Bytes() {
            assertThat(new JwtProperties(chaveBase64(32)).chaveEmBytes()).hasSize(32);
        }

        @Test
        void aceitaChaveGeradaPeloOpensslComQuebraDeLinhaNoFim() {
            // openssl rand -base64 48 gera 64 caracteres; copiar do terminal às vezes traz o \n junto
            assertThat(new JwtProperties(chaveBase64(48) + "\n").chaveEmBytes()).hasSize(48);
        }

        @Test
        void mensagensDeErroNaoIncluemAChave() {
            String chaveCurta = chaveBase64(16);
            assertThatThrownBy(() -> new JwtProperties(chaveCurta)).hasMessageNotContaining(chaveCurta);

            String naoBase64 = "segredo-que-nao-pode-vazar!";
            assertThatThrownBy(() -> new JwtProperties(naoBase64)).hasMessageNotContaining(naoBase64);
        }
    }

    @Test
    void chaveEmBytesDevolveOsBytesDecodificados() {
        byte[] original = new byte[40];
        for (int i = 0; i < original.length; i++) {
            original[i] = (byte) i;
        }
        JwtProperties props = new JwtProperties(Base64.getEncoder().encodeToString(original));

        assertThat(props.chaveEmBytes()).containsExactly(original);
    }

    @Test
    void toStringEscondeAChave() {
        String secret = chaveBase64(48);

        assertThat(new JwtProperties(secret).toString()).doesNotContain(secret).isEqualTo("JwtProperties[secret=***]");
    }

    /** Liga o record às propriedades do mesmo jeito que o Spring faz na subida, sem subir o contexto. */
    @Nested
    class LigacaoComAsPropriedades {

        private JwtProperties ligar(Map<String, String> propriedades) {
            Binder binder = new Binder(new MapConfigurationPropertySource(propriedades));
            return binder.bindOrCreate("contai.jwt", JwtProperties.class);
        }

        @Test
        void leContaiJwtSecret() {
            String secret = chaveBase64(48);

            assertThat(ligar(Map.of("contai.jwt.secret", secret)).chaveEmBytes())
                    .hasSize(48);
        }

        @Test
        void semAPropriedadeAAplicacaoNaoSobe() {
            assertThatThrownBy(() -> ligar(Map.of()))
                    .isInstanceOf(BindException.class)
                    .rootCause()
                    .hasMessage("JWT_SECRET não definido.");
        }

        @Test
        void aChaveDoPerfilDeTesteEValida() throws Exception {
            var props = new java.util.Properties();
            try (var in = getClass().getResourceAsStream("/application-test.properties")) {
                props.load(in);
            }

            assertThat(new JwtProperties(props.getProperty("contai.jwt.secret")).chaveEmBytes())
                    .hasSizeGreaterThanOrEqualTo(32);
        }
    }
}
