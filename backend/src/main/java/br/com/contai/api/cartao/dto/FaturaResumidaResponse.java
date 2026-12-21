package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.FaturaResumidaDto;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;

/** {@code total} negativo é o que a pessoa deve. */
public record FaturaResumidaResponse(
        YearMonth mesReferencia, LocalDate fechamento, LocalDate vencimento, SituacaoFatura situacao, String total) {

    public static FaturaResumidaResponse de(FaturaResumidaDto fatura) {
        return new FaturaResumidaResponse(
                fatura.mesReferencia(),
                fatura.fechamento(),
                fatura.vencimento(),
                fatura.situacao(),
                ValorMonetario.escrever(fatura.total()));
    }
}
