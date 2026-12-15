package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record LancamentoDto(
        UUID id,
        UUID contaId,
        TipoLancamento tipo,
        BigDecimal valor,
        LocalDate data,
        String descricao,
        UUID transferenciaId,
        boolean incluidoNoSaldoInicial) {

    public static LancamentoDto de(Lancamento lancamento) {
        return new LancamentoDto(
                lancamento.getId(),
                lancamento.getContaId(),
                lancamento.getTipo(),
                lancamento.getValor(),
                lancamento.getData(),
                lancamento.getDescricao(),
                lancamento.getTransferenciaId(),
                lancamento.isIncluidoNoSaldoInicial());
    }
}
