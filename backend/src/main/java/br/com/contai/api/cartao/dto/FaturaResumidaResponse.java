package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.FaturaResumidaDto;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * {@code total} negativo é o que a pessoa deve, já com o crédito da fatura anterior. {@code quitadaNaFatura} é o mês da
 * fatura paga que quitou esta junto: com ele, a fatura não muda mais. Nulo nas outras.
 */
public record FaturaResumidaResponse(
        YearMonth mesReferencia,
        LocalDate fechamento,
        LocalDate vencimento,
        SituacaoFatura situacao,
        String total,
        YearMonth quitadaNaFatura) {

    public static FaturaResumidaResponse de(FaturaResumidaDto fatura) {
        return new FaturaResumidaResponse(
                fatura.mesReferencia(),
                fatura.fechamento(),
                fatura.vencimento(),
                fatura.situacao(),
                ValorMonetario.escrever(fatura.total()),
                fatura.quitadaNaFatura());
    }
}
