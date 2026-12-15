package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Mapeamento TokenRenovacao ↔ TokenRenovacaoEntity, sem banco. Cada campo tem um valor diferente dos
 * outros do mesmo tipo (são cinco Instant e quatro UUID), para pegar campos trocados.
 */
class TokenRenovacaoEntityTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID FAMILIA_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID SUBSTITUIDO_POR = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final String HASH = TokenRenovacao.hashDe("valor-do-cookie");

    private static final Instant CRIADO_EM = Instant.parse("2026-01-01T08:00:00Z");
    private static final Instant REVOGADO_EM = Instant.parse("2026-01-02T09:00:00Z");
    private static final Instant EXPIRA_EM = Instant.parse("2026-01-08T08:00:00Z");
    private static final Instant FAMILIA_EXPIRA_EM = Instant.parse("2026-01-31T08:00:00Z");

    private static TokenRenovacao tokenSubstituido() {
        return TokenRenovacao.reconstituir(
                ID, USER_ID, HASH, FAMILIA_ID, CRIADO_EM, EXPIRA_EM, FAMILIA_EXPIRA_EM, REVOGADO_EM, SUBSTITUIDO_POR);
    }

    private static TokenRenovacao tokenVivo() {
        return TokenRenovacao.reconstituir(
                ID, USER_ID, HASH, FAMILIA_ID, CRIADO_EM, EXPIRA_EM, FAMILIA_EXPIRA_EM, null, null);
    }

    @Test
    void deCopiaCadaCampoParaACampoCertoDaEntidade() {
        TokenRenovacaoEntity entidade = TokenRenovacaoEntity.de(tokenSubstituido());

        assertThat(entidade)
                .hasFieldOrPropertyWithValue("id", ID)
                .hasFieldOrPropertyWithValue("userId", USER_ID)
                .hasFieldOrPropertyWithValue("hashToken", HASH)
                .hasFieldOrPropertyWithValue("familiaId", FAMILIA_ID)
                .hasFieldOrPropertyWithValue("criadoEm", CRIADO_EM)
                .hasFieldOrPropertyWithValue("expiraEm", EXPIRA_EM)
                .hasFieldOrPropertyWithValue("familiaExpiraEm", FAMILIA_EXPIRA_EM)
                .hasFieldOrPropertyWithValue("revogadoEm", REVOGADO_EM)
                .hasFieldOrPropertyWithValue("substituidoPor", SUBSTITUIDO_POR);
    }

    @Test
    void oHashTemOs64CaracteresDaColuna() {
        // A coluna é CHAR(64): um valor menor seria completado com espaços pelo Postgres
        assertThat(TokenRenovacaoEntity.de(tokenVivo()))
                .extracting("hashToken")
                .asString()
                .hasSize(64);
    }

    @Test
    void idaEVoltaPreservaTodosOsCampos() {
        TokenRenovacao original = tokenSubstituido();

        TokenRenovacao devolvido = TokenRenovacaoEntity.de(original).paraDominio();

        assertThat(devolvido).usingRecursiveComparison().isEqualTo(original);
    }

    @Test
    void idaEVoltaPreservaOsCamposOpcionaisNulos() {
        TokenRenovacao original = tokenVivo();

        TokenRenovacao devolvido = TokenRenovacaoEntity.de(original).paraDominio();

        assertThat(devolvido).usingRecursiveComparison().isEqualTo(original);
        assertThat(devolvido.getRevogadoEm()).isNull();
        assertThat(devolvido.getSubstituidoPor()).isNull();
    }

    @Test
    void oDevolvidoContinuaAvaliadoPelasRegrasDoDominio() {
        // 10 s depois de ser substituído: dentro da tolerância de 30 s (várias abas)
        Clock dezSegundosDepois = Clock.fixed(REVOGADO_EM.plusSeconds(10), ZoneOffset.UTC);
        TokenRenovacao substituido = TokenRenovacaoEntity.de(tokenSubstituido()).paraDominio();

        assertThat(substituido.avaliarUso(dezSegundosDepois)).isEqualTo(ResultadoUsoToken.REUSO_TOLERADO);

        // Um token vivo, antes de expirar, é válido
        Clock antesDeExpirar = Clock.fixed(CRIADO_EM.plusSeconds(60), ZoneOffset.UTC);
        TokenRenovacao vivo = TokenRenovacaoEntity.de(tokenVivo()).paraDominio();

        assertThat(vivo.avaliarUso(antesDeExpirar)).isEqualTo(ResultadoUsoToken.VALIDO);
    }
}
