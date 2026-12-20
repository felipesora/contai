package br.com.contai.application.cartao.dto;

import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;

public record FaturaEmAbertoDto(
        YearMonth mesReferencia, LocalDate fechamento, LocalDate vencimento, SituacaoFatura situacao) {}
