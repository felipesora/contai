package br.com.contai.application.fatura.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * As compras parceladas em andamento de um cartão, da que termina antes para a que termina depois. Os valores têm o
 * sinal da compra: negativos.
 */
public record ParceladasDto(BigDecimal totalRestante, List<Item> compras) {

    /**
     * @param valorDaCompra o total, com as parcelas já pagas
     * @param valorRestante a soma das parcelas que faltam pagar
     * @param proximaFatura o mês da primeira que falta pagar
     * @param ultimaFatura o mês em que a compra termina
     */
    public record Item(
            UUID compraId,
            String descricao,
            LocalDate data,
            Categoria categoria,
            BigDecimal valorDaCompra,
            int parcelas,
            int parcelasRestantes,
            BigDecimal valorRestante,
            YearMonth proximaFatura,
            BigDecimal valorDaProximaParcela,
            YearMonth ultimaFatura) {}

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {}
}
