package br.com.contai.application.recorrencia.dto;

import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Um previsto com os nomes para a tela, que podem ser de itens arquivados. Conta ou cartão: o outro é nulo.
 *
 * @param faturaPrevista só no cartão: a fatura em que o item cai pela data ou, se confirmado, a da compra
 * @param dataPrevista o dia em que era esperado; no confirmado pode ser outro que {@code data}
 * @param dataDaRegra o dia da regra, só quando ela o moveu para dia de banco
 */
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
        RecorrenciaDto.Cartao cartao,
        RecorrenciaDto.Categoria categoria,
        UUID lancamentoId,
        UUID compraId,
        YearMonth faturaPrevista,
        LocalDate dataPrevista,
        LocalDate dataDaRegra) {

    public static PrevistoDto de(
            Previsto previsto,
            br.com.contai.domain.conta.model.Conta conta,
            br.com.contai.domain.cartao.model.Cartao cartao,
            br.com.contai.domain.categoria.model.Categoria categoria,
            YearMonth faturaPrevista) {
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
                RecorrenciaDto.Cartao.de(cartao),
                RecorrenciaDto.Categoria.de(categoria),
                previsto.lancamentoId(),
                previsto.compraId(),
                faturaPrevista,
                previsto.dataPrevista(),
                previsto.dataDaRegra());
    }
}
