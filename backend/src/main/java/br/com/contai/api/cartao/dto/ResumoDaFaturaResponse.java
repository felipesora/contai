package br.com.contai.api.cartao.dto;

import br.com.contai.application.cartao.dto.ResumoDaFaturaDto;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;

/** {@code situacao} é FECHADA ou ABERTA. */
public record ResumoDaFaturaResponse(
        YearMonth mesReferencia, LocalDate fechamento, LocalDate vencimento, SituacaoFatura situacao) {

    public static ResumoDaFaturaResponse de(ResumoDaFaturaDto f) {
        return new ResumoDaFaturaResponse(f.mesReferencia(), f.fechamento(), f.vencimento(), f.situacao());
    }
}
