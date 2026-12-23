package br.com.contai.application.fatura.dto;

import br.com.contai.domain.cartao.model.TipoCompra;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Uma compra de fatura paga, com os nomes para a tela.
 *
 * @param parcelasAnteriores as da compra original que vieram antes: a tela soma nas duas para mostrar "7 de 10"
 * @param valor o da parcela, com sinal
 * @param conta a que pagou a fatura
 */
public record CompraPagaDto(
        UUID compraId,
        Cartao cartao,
        YearMonth mesFatura,
        TipoCompra tipo,
        LocalDate data,
        LocalDate dataPagamento,
        String descricao,
        int parcela,
        int parcelas,
        int parcelasAnteriores,
        BigDecimal valor,
        Conta conta,
        Categoria categoria) {

    /** Pode estar arquivado. */
    public record Cartao(UUID id, String nome) {}

    /** Pode estar arquivada. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {}
}
