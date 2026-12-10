package br.com.contai.domain.usuario.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Validade de 7 dias desde a renovação, 30 dias desde o login, rotação e reuso (ADR 0018). */
class TokenRenovacaoTest {

    private static final Instant LOGIN = Instant.parse("2026-12-10T12:00:00Z");
    private final Clock noLogin = Clock.fixed(LOGIN, ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();

    /** Relógio parado um tempo depois do login: é assim que o teste "viaja no tempo". */
    private Clock depoisDoLogin(Duration tempo) {
        return Clock.fixed(LOGIN.plus(tempo), ZoneOffset.UTC);
    }

    private TokenRenovacao tokenDoLogin() {
        return TokenRenovacao.emitirNoLogin(userId, "hash-a", noLogin);
    }

    @Nested
    class EmitirNoLogin {

        @Test
        void preencheOsDadosEAsDuasValidades() {
            TokenRenovacao t = tokenDoLogin();

            assertThat(t.getId()).isNotNull();
            assertThat(t.getUserId()).isEqualTo(userId);
            assertThat(t.getHashToken()).isEqualTo("hash-a");
            assertThat(t.getCriadoEm()).isEqualTo(LOGIN);
            assertThat(t.getExpiraEm()).isEqualTo(LOGIN.plus(Duration.ofDays(7)));
            assertThat(t.getFamiliaExpiraEm()).isEqualTo(LOGIN.plus(Duration.ofDays(30)));
        }

        @Test
        void nasceValidoESemRevogacao() {
            TokenRenovacao t = tokenDoLogin();

            assertThat(t.getRevogadoEm()).isNull();
            assertThat(t.getSubstituidoPor()).isNull();
            assertThat(t.avaliarUso(noLogin)).isEqualTo(ResultadoUsoToken.VALIDO);
        }

        @Test
        void cadaLoginComecaUmaFamiliaNova() {
            TokenRenovacao primeiro = tokenDoLogin();
            TokenRenovacao segundo = TokenRenovacao.emitirNoLogin(userId, "hash-b", noLogin);

            assertThat(primeiro.getFamiliaId()).isNotNull().isNotEqualTo(segundo.getFamiliaId());
        }
    }

    @Nested
    class Validade {

        @Test
        void validoAteUmSegundoAntesDosSeteDias() {
            TokenRenovacao t = tokenDoLogin();

            assertThat(t.avaliarUso(depoisDoLogin(Duration.ofDays(7).minusSeconds(1))))
                    .isEqualTo(ResultadoUsoToken.VALIDO);
        }

        @Test
        void expiradoNoInstanteExatoDosSeteDias() {
            TokenRenovacao t = tokenDoLogin();

            assertThat(t.avaliarUso(depoisDoLogin(Duration.ofDays(7)))).isEqualTo(ResultadoUsoToken.EXPIRADO);
        }

        @Test
        void expiradoQuandoAFamiliaVenceMesmoComExpiraEmNoFuturo() {
            // Dado incoerente vindo do banco: a checagem do teto de 30 dias não depende só do expiraEm.
            TokenRenovacao t = TokenRenovacao.reconstituir(
                    UUID.randomUUID(),
                    userId,
                    "hash-a",
                    UUID.randomUUID(),
                    LOGIN,
                    LOGIN.plus(Duration.ofDays(40)),
                    LOGIN.plus(Duration.ofDays(30)),
                    null,
                    null);

            assertThat(t.avaliarUso(depoisDoLogin(Duration.ofDays(30)))).isEqualTo(ResultadoUsoToken.EXPIRADO);
        }
    }

    @Nested
    class Rotacionar {

        @Test
        void novoTokenFicaNaMesmaFamiliaComOutroIdEOutroHash() {
            TokenRenovacao antigo = tokenDoLogin();

            TokenRenovacao novo = antigo.rotacionar("hash-b", depoisDoLogin(Duration.ofDays(1)));

            assertThat(novo.getId()).isNotEqualTo(antigo.getId());
            assertThat(novo.getHashToken()).isEqualTo("hash-b");
            assertThat(novo.getUserId()).isEqualTo(userId);
            assertThat(novo.getFamiliaId()).isEqualTo(antigo.getFamiliaId());
            assertThat(novo.getRevogadoEm()).isNull();
        }

        @Test
        void revogaOAntigoEApontaParaONovo() {
            TokenRenovacao antigo = tokenDoLogin();
            Clock umDiaDepois = depoisDoLogin(Duration.ofDays(1));

            TokenRenovacao novo = antigo.rotacionar("hash-b", umDiaDepois);

            assertThat(antigo.getRevogadoEm()).isEqualTo(Instant.now(umDiaDepois));
            assertThat(antigo.getSubstituidoPor()).isEqualTo(novo.getId());
        }

        @Test
        void seteDiasContamDaRenovacaoEOTetoDaFamiliaNaoAnda() {
            TokenRenovacao antigo = tokenDoLogin();
            Clock cincoDiasDepois = depoisDoLogin(Duration.ofDays(5));

            TokenRenovacao novo = antigo.rotacionar("hash-b", cincoDiasDepois);

            assertThat(novo.getCriadoEm()).isEqualTo(LOGIN.plus(Duration.ofDays(5)));
            assertThat(novo.getExpiraEm()).isEqualTo(LOGIN.plus(Duration.ofDays(12)));
            assertThat(novo.getFamiliaExpiraEm()).isEqualTo(LOGIN.plus(Duration.ofDays(30)));
        }

        @Test
        void pertoDosTrintaDiasOExpiraEmParaNoTetoDaFamilia() {
            TokenRenovacao antigo = TokenRenovacao.reconstituir(
                    UUID.randomUUID(),
                    userId,
                    "hash-a",
                    UUID.randomUUID(),
                    LOGIN.plus(Duration.ofDays(25)),
                    LOGIN.plus(Duration.ofDays(30)), // renovado no dia 25: 25 + 7 = 32, limitado ao teto do dia 30
                    LOGIN.plus(Duration.ofDays(30)),
                    null,
                    null);

            // Dia 28: agora + 7 seria o dia 35, mas a família vence no dia 30
            TokenRenovacao novo = antigo.rotacionar("hash-b", depoisDoLogin(Duration.ofDays(28)));

            assertThat(novo.getExpiraEm()).isEqualTo(LOGIN.plus(Duration.ofDays(30)));
        }

        @Test
        void quemRenovaTodoDiaPrecisaFazerLoginDeNovoAosTrintaDias() {
            TokenRenovacao atual = tokenDoLogin();
            for (int dia = 1; dia <= 29; dia++) {
                atual = atual.rotacionar("hash-dia-" + dia, depoisDoLogin(Duration.ofDays(dia)));
            }

            assertThat(atual.avaliarUso(depoisDoLogin(Duration.ofDays(30)))).isEqualTo(ResultadoUsoToken.EXPIRADO);
        }

        @Test
        void naoRenovaTokenExpirado() {
            TokenRenovacao t = tokenDoLogin();

            assertThatThrownBy(() -> t.rotacionar("hash-b", depoisDoLogin(Duration.ofDays(8))))
                    .isInstanceOf(RegraDeNegocioException.class);
            assertThat(t.getRevogadoEm()).isNull();
        }

        @Test
        void naoRenovaTokenJaRevogado() {
            TokenRenovacao t = tokenDoLogin();
            t.rotacionar("hash-b", depoisDoLogin(Duration.ofDays(1)));

            assertThatThrownBy(() -> t.rotacionar("hash-c", depoisDoLogin(Duration.ofDays(2))))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class Reuso {

        /** Token rotacionado 1 dia depois do login: revogado e substituído nesse instante. */
        private final Duration rotacao = Duration.ofDays(1);

        private TokenRenovacao tokenJaRotacionado() {
            TokenRenovacao t = tokenDoLogin();
            t.rotacionar("hash-b", depoisDoLogin(rotacao));
            return t;
        }

        @Test
        void reusoAos29SegundosETolerado() {
            TokenRenovacao t = tokenJaRotacionado();

            assertThat(t.avaliarUso(depoisDoLogin(rotacao.plusSeconds(29))))
                    .isEqualTo(ResultadoUsoToken.REUSO_TOLERADO);
        }

        @Test
        void reusoNoMesmoInstanteETolerado() {
            TokenRenovacao t = tokenJaRotacionado();

            assertThat(t.avaliarUso(depoisDoLogin(rotacao))).isEqualTo(ResultadoUsoToken.REUSO_TOLERADO);
        }

        @Test
        void reusoAos30SegundosJaESuspeito() {
            TokenRenovacao t = tokenJaRotacionado();

            assertThat(t.avaliarUso(depoisDoLogin(rotacao.plusSeconds(30))))
                    .isEqualTo(ResultadoUsoToken.REUSO_SUSPEITO);
        }

        @Test
        void reusoDiasDepoisESuspeito() {
            TokenRenovacao t = tokenJaRotacionado();

            assertThat(t.avaliarUso(depoisDoLogin(rotacao.plus(Duration.ofDays(2)))))
                    .isEqualTo(ResultadoUsoToken.REUSO_SUSPEITO);
        }

        @Test
        void revogadoSemSubstitutoNuncaETolerado() {
            // Revogado por logout ou troca de senha: não houve outra aba renovando
            TokenRenovacao t = TokenRenovacao.reconstituir(
                    UUID.randomUUID(),
                    userId,
                    "hash-a",
                    UUID.randomUUID(),
                    LOGIN,
                    LOGIN.plus(Duration.ofDays(7)),
                    LOGIN.plus(Duration.ofDays(30)),
                    LOGIN,
                    null);

            assertThat(t.avaliarUso(noLogin)).isEqualTo(ResultadoUsoToken.REUSO_SUSPEITO);
        }

        @Test
        void revogadoTemPrioridadeSobreExpirado() {
            TokenRenovacao t = tokenJaRotacionado();

            // 10 dias depois: o token também venceu, mas o reuso é o sinal que importa
            assertThat(t.avaliarUso(depoisDoLogin(Duration.ofDays(10)))).isEqualTo(ResultadoUsoToken.REUSO_SUSPEITO);
        }
    }

    @Nested
    class HashDe {

        @Test
        void bateComOValorConhecidoDoSha256() {
            // Vetor de teste oficial do SHA-256 para "abc"
            assertThat(TokenRenovacao.hashDe("abc"))
                    .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        }

        @Test
        void tem64CaracteresHexadecimaisMinusculos() {
            assertThat(TokenRenovacao.hashDe("qualquer-valor")).hasSize(64).matches("[0-9a-f]{64}");
        }

        @Test
        void mesmoValorGeraSempreOMesmoHashParaABuscaNoBanco() {
            assertThat(TokenRenovacao.hashDe("valor")).isEqualTo(TokenRenovacao.hashDe("valor"));
        }

        @Test
        void valoresDiferentesGeramHashesDiferentes() {
            assertThat(TokenRenovacao.hashDe("valor-1")).isNotEqualTo(TokenRenovacao.hashDe("valor-2"));
        }
    }
}
