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
 *
 * @param dataPrevista o dia em que a ocorrência era esperada, pela regra ou pelo ajuste. No pendente é igual a {@code
 *     data}; no confirmado, {@code data} é a do lançamento ou da compra e pode ser outra
 * @param dataDaRegra o dia da regra antes de passar para dia de banco, só quando a regra o moveu: a tela explica que
 *     o dia 10 era domingo. Nulo se não moveu ou se a data foi ajustada à mão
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
        UUID compraId,
        LocalDate dataPrevista,
        LocalDate dataDaRegra) {}
