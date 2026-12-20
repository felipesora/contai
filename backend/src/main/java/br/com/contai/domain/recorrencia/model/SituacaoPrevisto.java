package br.com.contai.domain.recorrencia.model;

public enum SituacaoPrevisto {
    /** A data ainda não chegou. */
    PREVISTO,
    /** A data é hoje. */
    A_CONFIRMAR,
    /** A data passou e ninguém confirmou nem pulou; continua atrasado depois de virar o mês. */
    ATRASADO,
    /** Tem lançamento ou compra. */
    CONFIRMADO,
    /** A pessoa disse que não aconteceu naquele mês. */
    PULADO
}
