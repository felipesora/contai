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
        boolean incluidoNoSaldoInicial,
        OutraContaDto outraConta) {

    /** Sem a outra conta: só transferência tem, e quem a conhece usa {@link #de(Lancamento, OutraContaDto)}. */
    public static LancamentoDto de(Lancamento lancamento) {
        return de(lancamento, null);
    }

    public static LancamentoDto de(Lancamento lancamento, OutraContaDto outraConta) {
        return new LancamentoDto(
                lancamento.getId(),
                lancamento.getContaId(),
                lancamento.getTipo(),
                lancamento.getValor(),
                lancamento.getData(),
                lancamento.getDescricao(),
                lancamento.getTransferenciaId(),
                lancamento.isIncluidoNoSaldoInicial(),
                outraConta);
    }
}
