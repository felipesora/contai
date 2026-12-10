package br.com.contai.domain.usuario.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

public class TokenRenovacao {

    private static final Duration VALIDADE = Duration.ofDays(7); // desde a última renovação
    private static final Duration VALIDADE_FAMILIA = Duration.ofDays(30); // desde o login
    private static final Duration TOLERANCIA_REUSO = Duration.ofSeconds(30); // várias abas renovando juntas

    private UUID id;
    private UUID userId;
    private String hashToken;
    private UUID familiaId;
    private Instant criadoEm;
    private Instant expiraEm;
    private Instant familiaExpiraEm;
    private Instant revogadoEm;
    private UUID substituidoPor;

    private TokenRenovacao() {}

    /* Primeiro token de uma familia nova, criado no login */
    public static TokenRenovacao emitirNoLogin(UUID userId, String hashToken, Clock clock) {
        Instant agora = Instant.now(clock);
        TokenRenovacao t = new TokenRenovacao();
        t.id = UUID.randomUUID();
        t.userId = userId;
        t.hashToken = hashToken;
        t.familiaId = UUID.randomUUID();
        t.criadoEm = agora;
        t.expiraEm = agora.plus(VALIDADE);
        t.familiaExpiraEm = agora.plus(VALIDADE_FAMILIA);
        return t;
    }

    public static TokenRenovacao reconstituir(
            UUID id,
            UUID userId,
            String hashToken,
            UUID familiaId,
            Instant criadoEm,
            Instant expiraEm,
            Instant familiaExpiraEm,
            Instant revogadoEm,
            UUID substituidoPor) {
        TokenRenovacao t = new TokenRenovacao();
        t.id = id;
        t.userId = userId;
        t.hashToken = hashToken;
        t.familiaId = familiaId;
        t.criadoEm = criadoEm;
        t.expiraEm = expiraEm;
        t.familiaExpiraEm = familiaExpiraEm;
        t.revogadoEm = revogadoEm;
        t.substituidoPor = substituidoPor;
        return t;
    }

    public ResultadoUsoToken avaliarUso(Clock clock) {
        Instant agora = Instant.now(clock);

        if (revogadoEm != null) {
            boolean foiSubstituido = substituidoPor != null;
            boolean dentroDaTolerencia = agora.isBefore(revogadoEm.plus(TOLERANCIA_REUSO));
            if (foiSubstituido && dentroDaTolerencia) {
                return ResultadoUsoToken.REUSO_TOLERADO;
            }
            return ResultadoUsoToken.REUSO_SUSPEITO;
        }

        if (!agora.isBefore(expiraEm) || !agora.isBefore(familiaExpiraEm)) {
            return ResultadoUsoToken.EXPIRADO;
        }

        return ResultadoUsoToken.VALIDO;
    }

    /* Revoga este token e devolve o que o substitui, na mesma familia */
    public TokenRenovacao rotacionar(String novoHash, Clock clock) {
        if (avaliarUso(clock) != ResultadoUsoToken.VALIDO) {
            throw new RegraDeNegocioException("Só um token válido pode ser renovado.");
        }

        Instant agora = Instant.now(clock);
        TokenRenovacao novo = new TokenRenovacao();
        novo.id = UUID.randomUUID();
        novo.userId = this.userId;
        novo.hashToken = novoHash;
        novo.familiaId = this.familiaId;
        novo.criadoEm = agora;
        novo.familiaExpiraEm = this.familiaExpiraEm;
        Instant seteDias = agora.plus(VALIDADE);
        novo.expiraEm = seteDias.isBefore(familiaExpiraEm) ? seteDias : familiaExpiraEm;

        this.revogadoEm = agora;
        this.substituidoPor = novo.id;
        return novo;
    }

    /* SHA-256 em hexadecimal (64 caracteres), o formato da coluna hash_token */
    public static String hashDe(String valor) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha256.digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getHashToken() {
        return hashToken;
    }

    public UUID getFamiliaId() {
        return familiaId;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }

    public Instant getFamiliaExpiraEm() {
        return familiaExpiraEm;
    }

    public Instant getRevogadoEm() {
        return revogadoEm;
    }

    public UUID getSubstituidoPor() {
        return substituidoPor;
    }
}
