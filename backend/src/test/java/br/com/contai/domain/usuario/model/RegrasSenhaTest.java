package br.com.contai.domain.usuario.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Mínimo em caracteres (como a pessoa vê) e máximo em bytes UTF-8 (o que o BCrypt lê).
 * "ç" ocupa 2 bytes e um emoji ocupa 4 bytes e 2 chars no Java, por isso aparecem nos limites.
 */
class RegrasSenhaTest {

    private static final String CEDILHA = "ç"; // 1 caractere, 2 bytes
    private static final String EMOJI = "😀"; // 1 caractere, 4 bytes, length() == 2

    private void assertValida(String senha) {
        assertThatCode(() -> RegrasSenha.validar(senha)).doesNotThrowAnyException();
    }

    private void assertInvalida(String senha, String trechoDaMensagem) {
        assertThatThrownBy(() -> RegrasSenha.validar(senha))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining(trechoDaMensagem);
    }

    @Test
    void senhaNulaEInvalida() {
        assertInvalida(null, "obrigatória");
    }

    @Nested
    class Minimo {

        @Test
        void vazia() {
            assertInvalida("", "mínimo 8");
        }

        @Test
        void seteCaracteresEInvalida() {
            assertInvalida("abc1234", "mínimo 8");
            assertInvalida("cabeça" + EMOJI, "mínimo 8");
        }

        @Test
        void oitoCaracteresEValida() {
            assertValida("gatoazul");
            assertValida("cabeças" + EMOJI); // 8 caracteres, 9 chars e 12 bytes
        }

        @Test
        void emojiContaComoUmCaractereENaoComoDois() {
            String quatroEmojis = "😀🐱🌵🎲";
            // Prova de que length() não serve: ele diria 8 e a senha passaria.
            assertThat(quatroEmojis.length()).isEqualTo(8);

            assertInvalida(quatroEmojis, "mínimo 8");
        }

        @Test
        void oitoEmojisEValida() {
            assertValida("😀🐱🌵🎲".repeat(2)); // 8 caracteres e 32 bytes
        }

        @Test
        void espacosContamESaoParteDaSenha() {
            // Com trim() viraria "senha123" e seria recusada por ser comum: a senha não pode ser cortada.
            assertValida(" senha123 ");
        }
    }

    @Nested
    class Maximo {

        @Test
        void setentaEDoisBytesEValida() {
            assertValida("ab".repeat(36));
        }

        @Test
        void setentaETresBytesEInvalida() {
            assertInvalida("a".repeat(73), "72 bytes");
        }

        @Test
        void trintaESeisCedilhasSao72BytesEValida() {
            assertValida("çã".repeat(18));
        }

        @Test
        void trintaESeteCedilhasSao74BytesEInvalidaMesmoComPoucosCaracteres() {
            String senha = CEDILHA.repeat(37);
            assertThat(senha.getBytes(StandardCharsets.UTF_8)).hasSize(74);

            assertInvalida(senha, "72 bytes");
        }

        @Test
        void acentoNoLimiteContaDoisBytes() {
            assertValida("a".repeat(70) + CEDILHA); // 72 bytes
            assertInvalida("a".repeat(71) + CEDILHA, "72 bytes"); // 73 bytes
        }

        @Test
        void emojisNoLimite() {
            assertValida("😀🐱".repeat(9)); // 72 bytes
            assertInvalida(EMOJI.repeat(19), "72 bytes"); // 76 bytes
        }
    }

    @Nested
    class MuitoComum {

        private static final String MENSAGEM = "Essa senha é muito comum e fácil de adivinhar. Escolha outra.";

        @ParameterizedTest
        @ValueSource(strings = {"12345678", "senha123", "SENHA123", "Senha@123", "FlaMengo", "contai2026"})
        void recusadaSemDiferenciarMaiusculas(String senha) {
            assertInvalida(senha, MENSAGEM);
        }

        @ParameterizedTest
        @ValueSource(strings = {"99999999", "aaaaaaaaaaaa", "çççççççç", "😀😀😀😀😀😀😀😀", "        "})
        void umCaractereSoRepetidoERecusado(String senha) {
            assertInvalida(senha, MENSAGEM);
        }

        @ParameterizedTest
        @ValueSource(strings = {"minha12345678", "gato azul", "gato azul feliz", "gatoazulfeliz"})
        void aceitaAQueSoContemUmaComumEAsFrases(String senha) {
            assertValida(senha);
        }

        /** Fora disso, a senha estaria na lista mas nunca seria comparada. */
        @Test
        void todaSenhaDaListaTemOitoCaracteresOuMaisEMinusculas() {
            assertThat(SenhasComuns.TODAS).hasSizeGreaterThan(300).allSatisfy(senha -> {
                assertThat(senha).hasSizeGreaterThanOrEqualTo(8).isEqualTo(senha.toLowerCase(Locale.ROOT));
                assertInvalida(senha, MENSAGEM);
            });
        }
    }
}
