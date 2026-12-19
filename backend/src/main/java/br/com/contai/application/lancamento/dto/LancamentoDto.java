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
        OutraContaDto outraConta,
        CategoriaDoLancamentoDto categoria) {

    /** Transferência: tem a outra conta e nunca tem categoria. */
    public static LancamentoDto de(Lancamento lancamento, OutraContaDto outraConta) {
        return de(lancamento, outraConta, null);
    }

    /** Receita, despesa ou saldo inicial: nunca tem outra conta; a categoria pode ser nula. */
    public static LancamentoDto de(Lancamento lancamento, CategoriaDoLancamentoDto categoria) {
        return de(lancamento, null, categoria);
    }

    public static LancamentoDto de(
            Lancamento lancamento, OutraContaDto outraConta, CategoriaDoLancamentoDto categoria) {
        return new LancamentoDto(
                lancamento.getId(),
                lancamento.getContaId(),
                lancamento.getTipo(),
                lancamento.getValor(),
                lancamento.getData(),
                lancamento.getDescricao(),
                lancamento.getTransferenciaId(),
                lancamento.isIncluidoNoSaldoInicial(),
                outraConta,
                categoria);
    }
}
