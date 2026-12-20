package br.com.contai.application.fatura.dto;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.lancamento.model.Lancamento;
import java.math.BigDecimal;
import java.time.YearMonth;

/** A parcela de uma compra numa fatura paga, com o lançamento que pagou a fatura. */
public record CompraPaga(Compra compra, int parcela, YearMonth mesFatura, Lancamento pagamento) {

    /** O da parcela, com sinal: o estorno é positivo. */
    public BigDecimal valor() {
        return compra.valorDaParcela(parcela);
    }
}
