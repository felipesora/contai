package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Transferencia;
import java.util.UUID;

public record TransferenciaDto(UUID transferenciaId, LancamentoDto saida, LancamentoDto entrada) {

    /** A saída aponta para o destino, e a entrada para a origem. */
    public static TransferenciaDto de(Transferencia transferencia, Conta origem, Conta destino) {
        return new TransferenciaDto(
                transferencia.transferenciaId(),
                LancamentoDto.de(transferencia.saida(), origem.getTipo(), OutraContaDto.de(destino)),
                LancamentoDto.de(transferencia.entrada(), destino.getTipo(), OutraContaDto.de(origem)));
    }
}
