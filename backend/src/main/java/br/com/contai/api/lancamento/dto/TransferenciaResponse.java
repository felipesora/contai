package br.com.contai.api.lancamento.dto;

import br.com.contai.application.lancamento.dto.TransferenciaDto;
import java.util.UUID;

/** As duas linhas da transferência: a saída (negativa) na origem e a entrada (positiva) no destino. */
public record TransferenciaResponse(UUID transferenciaId, LancamentoResponse saida, LancamentoResponse entrada) {

    public static TransferenciaResponse de(TransferenciaDto transferencia) {
        return new TransferenciaResponse(
                transferencia.transferenciaId(),
                LancamentoResponse.de(transferencia.saida()),
                LancamentoResponse.de(transferencia.entrada()));
    }
}
