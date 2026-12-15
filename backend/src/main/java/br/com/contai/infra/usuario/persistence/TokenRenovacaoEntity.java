package br.com.contai.infra.usuario.persistence;

import br.com.contai.domain.usuario.model.TokenRenovacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Espelho da tabela token_renovacao. As regras (avaliarUso, rotacionar) ficam no TokenRenovacao do domínio. */
@Entity
@Table(name = "token_renovacao")
public class TokenRenovacaoEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    // A coluna é CHAR(64); sem isto o Hibernate espera varchar e o ddl-auto=validate recusa a subida
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "hash_token", nullable = false, length = 64)
    private String hashToken;

    @Column(name = "familia_id", nullable = false)
    private UUID familiaId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "expira_em", nullable = false)
    private Instant expiraEm;

    @Column(name = "familia_expira_em", nullable = false)
    private Instant familiaExpiraEm;

    @Column(name = "revogado_em")
    private Instant revogadoEm;

    @Column(name = "substituido_por")
    private UUID substituidoPor;

    /** Só para o Hibernate. */
    protected TokenRenovacaoEntity() {}

    static TokenRenovacaoEntity de(TokenRenovacao token) {
        TokenRenovacaoEntity e = new TokenRenovacaoEntity();
        e.id = token.getId();
        e.userId = token.getUserId();
        e.hashToken = token.getHashToken();
        e.familiaId = token.getFamiliaId();
        e.criadoEm = token.getCriadoEm();
        e.expiraEm = token.getExpiraEm();
        e.familiaExpiraEm = token.getFamiliaExpiraEm();
        e.revogadoEm = token.getRevogadoEm();
        e.substituidoPor = token.getSubstituidoPor();
        return e;
    }

    TokenRenovacao paraDominio() {
        return TokenRenovacao.reconstituir(
                id, userId, hashToken, familiaId, criadoEm, expiraEm, familiaExpiraEm, revogadoEm, substituidoPor);
    }
}
