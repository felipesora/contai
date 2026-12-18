package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Pendente ou pulado: valor, conta e categoria da recorrência. Confirmado: os do lançamento, com {@code lancamentoId}.
 */
public record PrevistoResponse(
        UUID recorrenciaId,
        YearMonth mesReferencia,
        String nome,
        TipoMovimento tipo,
        SituacaoPrevisto situacao,
        LocalDate data,
        boolean dataAjustada,
        String valor,
        RecorrenciaResponse.Conta conta,
        RecorrenciaResponse.Categoria categoria,
        UUID lancamentoId) {

    public static PrevistoResponse de(PrevistoDto p) {
        return new PrevistoResponse(
                p.recorrenciaId(),
                p.mesReferencia(),
                p.nome(),
                p.tipo(),
                p.situacao(),
                p.data(),
                p.dataAjustada(),
                ValorMonetario.escrever(p.valor()),
                new RecorrenciaResponse.Conta(
                        p.conta().id(), p.conta().nome(), p.conta().arquivada()),
                p.categoria() == null
                        ? null
                        : new RecorrenciaResponse.Categoria(
                                p.categoria().id(), p.categoria().nome()),
                p.lancamentoId());
    }
}
