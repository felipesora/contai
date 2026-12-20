package br.com.contai.domain.cartao.model;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

/** Compra sem descrição nem categoria, feita hoje, para testes em que só valor, parcelas e fatura importam. */
public final class CompraDeTeste {

    private CompraDeTeste() {}

    public static Compra criar(
            Cartao cartao, TipoCompra tipo, BigDecimal valor, int parcelas, LocalDate hoje, YearMonth fatura) {
        Clock clock = Clock.systemUTC();
        return Compra.criar(cartao, tipo, valor, parcelas, hoje, null, null, fatura, false, hoje, clock);
    }
}
