package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.lancamento.model.Transferencia;
import java.util.UUID;

public record TransferenciaDto(UUID transferenciaId, LancamentoDto saida, LancamentoDto entrada) {

    public static TransferenciaDto de(Transferencia transferencia) {
        return new TransferenciaDto(
                transferencia.transferenciaId(),
                LancamentoDto.de(transferencia.saida()),
                LancamentoDto.de(transferencia.entrada()));
    }
}
