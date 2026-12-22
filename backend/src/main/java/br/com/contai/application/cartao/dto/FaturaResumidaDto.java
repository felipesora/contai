package br.com.contai.application.cartao.dto;

import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Uma fatura sem os itens, para as listas.
 *
 * @param quitadaNaFatura o mês da fatura paga que quitou esta junto; nulo nas outras
 */
public record FaturaResumidaDto(
        YearMonth mesReferencia,
        LocalDate fechamento,
        LocalDate vencimento,
        SituacaoFatura situacao,
        BigDecimal total,
        YearMonth quitadaNaFatura) {

    public static FaturaResumidaDto de(Fatura fatura) {
        return new FaturaResumidaDto(
                fatura.mesReferencia(),
                fatura.datas().fechamento(),
                fatura.datas().vencimento(),
                fatura.situacao(),
                fatura.total(),
                fatura.quitadaNa());
    }
}
