package br.com.contai.domain.lancamento.model;

public enum TipoLancamento {
    RECEITA,
    DESPESA,
    TRANSFERENCIA,
    SALDO_INICIAL,
    /** Saída da conta, sem categoria: as categorias estão nas compras da fatura (ADR 0027). */
    PAGAMENTO_FATURA
}
