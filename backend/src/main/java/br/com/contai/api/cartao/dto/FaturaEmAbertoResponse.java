package br.com.contai.api.cartao.dto;

import br.com.contai.application.cartao.dto.FaturaEmAbertoDto;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;

/** {@code situacao} é FECHADA ou ABERTA. */
public record FaturaEmAbertoResponse(
        YearMonth mesReferencia, LocalDate fechamento, LocalDate vencimento, SituacaoFatura situacao) {

    public static FaturaEmAbertoResponse de(FaturaEmAbertoDto f) {
        return new FaturaEmAbertoResponse(f.mesReferencia(), f.fechamento(), f.vencimento(), f.situacao());
    }
}
