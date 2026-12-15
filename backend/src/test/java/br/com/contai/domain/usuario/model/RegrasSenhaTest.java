package br.com.contai.domain.usuario.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
            assertInvalida("", "mínimo 10");
        }

        @Test
        void noveCaracteresEInvalida() {
            assertInvalida("a".repeat(9), "mínimo 10");
        }

        @Test
        void dezCaracteresEValida() {
            assertValida("a".repeat(10));
        }

        @Test
        void emojiContaComoUmCaractereENaoComoDois() {
            String cincoEmojis = EMOJI.repeat(5);
            // Prova de que length() não serve: ele diria 10 e a senha passaria.
            assertThat(cincoEmojis.length()).isEqualTo(10);

            assertInvalida(cincoEmojis, "mínimo 10");
        }

        @Test
        void dezEmojisEValida() {
            assertValida(EMOJI.repeat(10)); // 10 caracteres e 40 bytes
        }

        @Test
        void espacosContamESaoParteDaSenha() {
            // Com trim() viraria "senha123" (8) e seria recusada: a senha não pode ser cortada.
            assertValida(" senha123 ");
        }
    }

    @Nested
    class Maximo {

        @Test
        void setentaEDoisBytesEValida() {
            assertValida("a".repeat(72));
        }

        @Test
        void setentaETresBytesEInvalida() {
            assertInvalida("a".repeat(73), "72 bytes");
        }

        @Test
        void trintaESeisCedilhasSao72BytesEValida() {
            assertValida(CEDILHA.repeat(36));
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
            assertValida(EMOJI.repeat(18)); // 72 bytes
            assertInvalida(EMOJI.repeat(19), "72 bytes"); // 76 bytes
        }
    }
}
