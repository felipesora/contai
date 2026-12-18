package br.com.contai.application.recorrencia.dto;

import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Um previsto com o nome da conta e da categoria; as duas podem estar arquivadas. */
public record PrevistoDto(
        UUID recorrenciaId,
        YearMonth mesReferencia,
        String nome,
        TipoMovimento tipo,
        SituacaoPrevisto situacao,
        LocalDate data,
        boolean dataAjustada,
        BigDecimal valor,
        RecorrenciaDto.Conta conta,
        RecorrenciaDto.Categoria categoria,
        UUID lancamentoId) {

    public static PrevistoDto de(
            Previsto previsto,
            br.com.contai.domain.conta.model.Conta conta,
            br.com.contai.domain.categoria.model.Categoria categoria) {
        return new PrevistoDto(
                previsto.recorrenciaId(),
                previsto.mesReferencia(),
                previsto.nome(),
                previsto.tipo(),
                previsto.situacao(),
                previsto.data(),
                previsto.dataAjustada(),
                previsto.valor(),
                RecorrenciaDto.Conta.de(conta),
                RecorrenciaDto.Categoria.de(categoria),
                previsto.lancamentoId());
    }
}
