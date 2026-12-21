package br.com.contai.domain.fatura.model;

public enum SituacaoFatura {
    /** Tem pagamento. */
    PAGA,
    /** A fatura anterior ainda não fechou: só recebe parcelas. */
    FUTURA,
    /** Recebe as compras de hoje. */
    ABERTA,
    /** Fechou com total zero ou a favor da pessoa: não há o que pagar. */
    SEM_COBRANCA,
    /** Fechou e espera o pagamento, até o dia do vencimento. */
    FECHADA,
    /** Passou do vencimento sem pagamento. */
    ATRASADA
}
