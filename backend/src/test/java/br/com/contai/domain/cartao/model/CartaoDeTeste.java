package br.com.contai.domain.cartao.model;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/** Cartão para testes em que só as regras de data importam. */
public final class CartaoDeTeste {

    private CartaoDeTeste() {}

    public static Cartao com(RegrasDoCartao regras) {
        UUID id = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        YearMonth dezembro = YearMonth.of(2026, 12);
        return Cartao.reconstituir(id, userId, "Nubank", contaId, null, regras, dezembro, false, Instant.EPOCH);
    }
}
