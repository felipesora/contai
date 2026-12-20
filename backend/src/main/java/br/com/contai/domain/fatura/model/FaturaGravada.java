package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/**
 * A linha que o banco guarda de uma fatura, só quando a pessoa ajusta uma data ou paga (ADR 0027). Itens, total e
 * situação são calculados: ver {@link Fatura}.
 *
 * @param ajuste nunca nulo; sem ajuste, as duas datas dele são nulas
 * @param lancamentoId o pagamento, ou nulo se não foi paga
 */
public record FaturaGravada(
        UUID id,
        UUID userId,
        UUID cartaoId,
        YearMonth mesReferencia,
        AjusteDeDatas ajuste,
        UUID lancamentoId,
        Instant criadoEm) {

    public boolean isPaga() {
        return lancamentoId != null;
    }
}
