package br.com.contai.domain.recorrencia.model;

import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Uma ocorrência de recorrência como a tela mostra. Pendente ou pulada, valor, conta ou cartão e categoria vêm da
 * recorrência; confirmada, vêm do lançamento, com {@code lancamentoId}, ou da compra, com {@code compraId}. Só um dos
 * dois, conta ou cartão, não é nulo. {@code dataAjustada} diz se a data veio de um ajuste.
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
        UUID cartaoId,
        UUID categoriaId,
        UUID lancamentoId,
        UUID compraId) {}
