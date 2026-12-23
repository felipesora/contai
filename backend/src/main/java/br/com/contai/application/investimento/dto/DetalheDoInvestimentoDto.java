package br.com.contai.application.investimento.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Um produto e o histórico dele, do mais novo para o mais antigo, sem o saldo inicial. */
public record DetalheDoInvestimentoDto(InvestimentoDto produto, List<Item> historico) {

    /** RECEITA e DESPESA só existem em dados de antes da ADR 0030. */
    public enum Tipo {
        VALOR,
        APLICACAO,
        RESGATE,
        RECEITA,
        DESPESA
    }

    /**
     * @param transferenciaId só em APLICACAO e RESGATE
     * @param valor sempre positivo ou zero: o tipo diz o sentido
     * @param variacao só em VALOR
     * @param incluidoNoSaldoDaConta só em APLICACAO e RESGATE: se já estava no saldo informado da outra conta
     * @param conta a outra conta da transferência; pode ser outro produto, em dados antigos
     */
    public record Item(
            Tipo tipo,
            UUID id,
            UUID transferenciaId,
            LocalDate data,
            BigDecimal valor,
            BigDecimal variacao,
            String descricao,
            Boolean incluidoNoSaldoDaConta,
            Conta conta) {}

    public record Conta(UUID id, String nome, boolean arquivada) {}
}
