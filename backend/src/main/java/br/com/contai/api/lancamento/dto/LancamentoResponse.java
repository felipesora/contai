package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.time.LocalDate;
import java.util.UUID;

public record LancamentoResponse(
        UUID id,
        UUID contaId,
        TipoLancamento tipo,
        String valor,
        LocalDate data,
        String descricao,
        UUID transferenciaId,
        boolean incluidoNoSaldoInicial) {

    public static LancamentoResponse de(LancamentoDto lancamento) {
        return new LancamentoResponse(
                lancamento.id(),
                lancamento.contaId(),
                lancamento.tipo(),
                ValorMonetario.escrever(lancamento.valor()),
                lancamento.data(),
                lancamento.descricao(),
                lancamento.transferenciaId(),
                lancamento.incluidoNoSaldoInicial());
    }
}
