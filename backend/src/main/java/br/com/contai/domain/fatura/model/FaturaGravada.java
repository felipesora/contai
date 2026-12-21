package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/**
 * A linha que o banco guarda de uma fatura, só quando a pessoa ajusta uma data ou paga (ADR 0027). Itens, total e
 * situação são calculados: ver {@link Fatura}.
 *
 * @param ajuste nunca nulo; sem ajuste, é {@link AjusteDeDatas#NENHUM}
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

    public static FaturaGravada nova(Cartao cartao, YearMonth mes, Clock clock) {
        UUID userId = cartao.getUserId();
        UUID cartaoId = cartao.getId();
        Instant agora = Instant.now(clock);
        return new FaturaGravada(UUID.randomUUID(), userId, cartaoId, mes, AjusteDeDatas.NENHUM, null, agora);
    }

    public FaturaGravada comAjuste(AjusteDeDatas novo) {
        return new FaturaGravada(id, userId, cartaoId, mesReferencia, novo, lancamentoId, criadoEm);
    }

    public FaturaGravada comPagamento(UUID pagamentoId) {
        return new FaturaGravada(id, userId, cartaoId, mesReferencia, ajuste, pagamentoId, criadoEm);
    }

    public boolean isPaga() {
        return lancamentoId != null;
    }
}
