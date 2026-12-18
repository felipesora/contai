package br.com.contai.domain.shared.model;

/**
 * Sentido do dinheiro para o cálculo de dia útil (ADR 0025). Existe à parte de {@code TipoCategoria} e
 * {@code TipoLancamento} porque o domínio compartilhado não pode depender de módulos.
 */
public enum TipoMovimento {
    RECEITA,
    DESPESA
}
