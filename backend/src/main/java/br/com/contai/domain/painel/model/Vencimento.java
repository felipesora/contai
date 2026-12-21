package br.com.contai.domain.painel.model;

import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Uma linha dos próximos vencimentos (ADR 0028): uma ocorrência de recorrência ou uma fatura. O valor tem o sinal do
 * resto da API: negativo é o que sai.
 *
 * @param contaId na recorrência de conta, a dela; na fatura, a que costuma pagar; nula na recorrência de cartão
 * @param cartaoId nulo na recorrência de conta
 * @param recorrenciaId nulo na fatura
 * @param mesReferencia o da ocorrência ou o da fatura, para a tela chamar a rota de confirmar ou de pagar
 * @param acao nula na fatura que ainda não fechou: ainda não dá para pagar
 * @param dataDaRegra só na recorrência que a regra moveu para dia de banco: o dia antes de mover
 */
public record Vencimento(
        Tipo tipo,
        LocalDate data,
        boolean atrasado,
        String nome,
        TipoMovimento movimento,
        BigDecimal valor,
        UUID contaId,
        UUID cartaoId,
        UUID categoriaId,
        UUID recorrenciaId,
        YearMonth mesReferencia,
        Acao acao,
        LocalDate dataDaRegra) {

    public enum Tipo {
        RECORRENCIA,
        FATURA
    }

    public enum Acao {
        CONFIRMAR,
        PAGAR
    }
}
