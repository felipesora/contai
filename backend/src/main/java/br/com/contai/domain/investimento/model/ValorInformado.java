package br.com.contai.domain.investimento.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Quanto a pessoa disse que o produto valia num dia, já sem imposto (ADR 0030). Só existe um por produto e dia.
 *
 * @param contaId o produto, que é uma conta do tipo INVESTIMENTO
 */
public record ValorInformado(
        UUID id, UUID userId, UUID contaId, BigDecimal valor, LocalDate data, Instant informadoEm) {}
