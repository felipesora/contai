package br.com.contai.domain.recorrencia.model;

import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Uma ocorrência de recorrência como a tela mostra. Pendente ou pulada, valor, conta e categoria vêm da recorrência;
 * confirmada, vêm do lançamento, com {@code lancamentoId}. {@code dataAjustada} diz se a data veio de um ajuste.
 */
public record Previsto(
        UUID recorrenciaId,
        YearMonth mesReferencia,
        String nome,
        TipoMovimento tipo,
        SituacaoPrevisto situacao,
        LocalDate data,
        boolean dataAjustada,
        BigDecimal valor,
        UUID contaId,
        UUID categoriaId,
        UUID lancamentoId) {}
