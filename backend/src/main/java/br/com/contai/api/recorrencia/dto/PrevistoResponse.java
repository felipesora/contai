package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Pendente ou pulado: valor, conta ou cartão e categoria da recorrência. Confirmado: os do lançamento, com {@code
 * lancamentoId}, ou os da compra, com {@code compraId}. {@code faturaPrevista} só vem no cartão: a fatura em que o item
 * cai. {@code dataPrevista} é o dia em que era esperado, e {@code dataDaRegra} só vem quando a regra o moveu para dia
 * de banco.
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
        RecorrenciaResponse.Cartao cartao,
        RecorrenciaResponse.Categoria categoria,
        UUID lancamentoId,
        UUID compraId,
        YearMonth faturaPrevista,
        LocalDate dataPrevista,
        LocalDate dataDaRegra) {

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
                RecorrenciaResponse.Conta.de(p.conta()),
                RecorrenciaResponse.Cartao.de(p.cartao()),
                p.categoria() == null
                        ? null
                        : new RecorrenciaResponse.Categoria(
                                p.categoria().id(), p.categoria().nome()),
                p.lancamentoId(),
                p.compraId(),
                p.faturaPrevista(),
                p.dataPrevista(),
                p.dataDaRegra());
    }
}
