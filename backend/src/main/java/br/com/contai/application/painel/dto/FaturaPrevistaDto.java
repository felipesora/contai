package br.com.contai.application.painel.dto;

import br.com.contai.domain.painel.model.FaturaAPagar;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/** Quanto a fatura atual de um cartão deve dar até fechar. Valores com o sinal das compras: negativo é o que se deve. */
public record FaturaPrevistaDto(
        UUID cartaoId,
        YearMonth mesReferencia,
        BigDecimal totalPrevisto,
        BigDecimal totalDasRecorrencias,
        int quantidadeDeRecorrencias) {

    public static FaturaPrevistaDto de(FaturaAPagar fatura) {
        return new FaturaPrevistaDto(
                fatura.cartaoId(),
                fatura.fatura().mesReferencia(),
                fatura.totalPrevisto(),
                fatura.totalDasRecorrencias(),
                fatura.recorrencias().size());
    }
}
