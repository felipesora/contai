package br.com.contai.infra.usuario.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

/** BCrypt de verdade, sem banco: cada codificação leva perto de 100 ms (custo 10). */
class CodificadorSenhaBCryptTest {

    private static final String SENHA = "senha-forte-123";

    private final CodificadorSenhaBCrypt codificador = new CodificadorSenhaBCrypt();

    @Nested
    class Codificar {

        @Test
        void oHashSaiComOPrefixoDoAlgoritmo() {
            assertThat(codificador.codificar(SENHA)).startsWith("{bcrypt}$2a$10$");
        }

        @Test
        void oHashNaoContemASenha() {
            assertThat(codificador.codificar(SENHA)).doesNotContain(SENHA);
        }

        @Test
        void aMesmaSenhaGeraHashesDiferentesPorCausaDoSalt() {
            String primeiro = codificador.codificar(SENHA);
            String segundo = codificador.codificar(SENHA);

            assertThat(primeiro).isNotEqualTo(segundo);
            assertThat(codificador.confere(SENHA, primeiro)).isTrue();
            assertThat(codificador.confere(SENHA, segundo)).isTrue();
        }
    }

    @Nested
    class Confere {

        @Test
        void senhaCertaConfere() {
            assertThat(codificador.confere(SENHA, codificador.codificar(SENHA))).isTrue();
        }

        @Test
        void senhaErradaNaoConfere() {
            String hash = codificador.codificar(SENHA);

            assertThat(codificador.confere("senha-forte-124", hash)).isFalse();
            assertThat(codificador.confere("SENHA-FORTE-123", hash)).isFalse();
            assertThat(codificador.confere("", hash)).isFalse();
        }

        @Test
        void aSenhaDoSeedDeDevConfereComOHashDoSeed() {
            // Mesmo hash de db/dev/R__usuario_dev.sql: se o seed ou o codificador mudar, o login de dev quebra
            String hashDoSeed = "{bcrypt}$2a$10$RhWDLQG6po4X/hO0Mh3V1O51QYg0JjUGSNlRKTAovxcIwMHFaj3EK";

            assertThat(codificador.confere("contai-dev-123", hashDoSeed)).isTrue();
        }

        @Test
        void aceitaHashNoopComoODaMigrationV2() {
            // A V2 deu às linhas antigas um hash {noop} aleatório: o encoder delegado entende o prefixo
            assertThat(codificador.confere("valor-qualquer", "{noop}valor-qualquer"))
                    .isTrue();
            assertThat(codificador.confere("outro-valor", "{noop}valor-qualquer"))
                    .isFalse();
        }

        @Test
        void senhaOuHashNuloNaoConfereNemLancaExcecao() {
            String hash = codificador.codificar(SENHA);

            assertThat(codificador.confere(null, hash)).isFalse();
            assertThat(codificador.confere(SENHA, null)).isFalse();
            assertThat(codificador.confere(null, null)).isFalse();
        }
    }

    /** O limite de 72 bytes é em bytes UTF-8, não em caracteres: "ç" ocupa 2 bytes. */
    @Nested
    class LimiteDe72Bytes {

        private final String com72Bytes = "ç".repeat(36); // 36 caracteres, 72 bytes
        private final String com73Bytes = com72Bytes + "a";

        @Test
        void osValoresDoTesteTemOTamanhoQueDizem() {
            assertThat(com72Bytes.getBytes(StandardCharsets.UTF_8)).hasSize(72);
            assertThat(com73Bytes.getBytes(StandardCharsets.UTF_8)).hasSize(73);
        }

        @Test
        void senhaComExatamente72BytesFunciona() {
            String hash = codificador.codificar(com72Bytes);

            assertThat(codificador.confere(com72Bytes, hash)).isTrue();
        }

        @Test
        void senhaComMaisDe72BytesNaoConfereNemLancaExcecao() {
            // O caso do login: a tela não limita o tamanho, e isto não pode virar 500
            String hash = codificador.codificar(SENHA);

            assertThat(codificador.confere(com73Bytes, hash)).isFalse();
            assertThat(codificador.confere("a".repeat(1000), hash)).isFalse();
        }

        @Test
        void senhaDe72BytesSeguidaDeQualquerCoisaNaoConfere() {
            // O motivo da checagem: o BCrypt só olha os primeiros 72 bytes
            String hash = codificador.codificar(com72Bytes);

            assertThat(codificador.confere(com73Bytes, hash)).isFalse();
            assertThat(codificador.confere(com72Bytes + "qualquer-coisa", hash)).isFalse();
        }

        @Test
        void semAChecagemOBCryptAceitariaASenhaComSobra() {
            // Documenta o comportamento do BCrypt que a checagem do confere corrige. Se uma versão nova
            // do Spring Security passar a recusar senha longa, este teste falha e a checagem pode ser revista.
            var encoderPuro = PasswordEncoderFactories.createDelegatingPasswordEncoder();
            String hash = encoderPuro.encode(com72Bytes);

            assertThat(encoderPuro.matches(com73Bytes, hash)).isTrue();
        }

        @Test
        void codificarSenhaComMaisDe72BytesLancaExcecao() {
            // Não chega a acontecer: o RegrasSenha recusa antes, no cadastro e na troca de senha
            assertThatThrownBy(() -> codificador.codificar(com73Bytes)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
