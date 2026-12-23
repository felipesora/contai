package br.com.contai.application.cartao.dto;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** A compra com o nome da categoria para a tela. */
public record CompraDto(
        UUID id,
        UUID cartaoId,
        TipoCompra tipo,
        BigDecimal valor,
        int parcelas,
        int parcelasAnteriores,
        LocalDate data,
        String descricao,
        Categoria categoria,
        YearMonth primeiraFatura,
        YearMonth ultimaFatura) {

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        static Categoria de(br.com.contai.domain.categoria.model.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.getId(), categoria.getNome());
        }
    }

    public static CompraDto de(Compra compra, br.com.contai.domain.categoria.model.Categoria categoria) {
        return new CompraDto(
                compra.getId(),
                compra.getCartaoId(),
                compra.getTipo(),
                compra.getValor(),
                compra.getParcelas(),
                compra.getParcelasAnteriores(),
                compra.getData(),
                compra.getDescricao(),
                Categoria.de(categoria),
                compra.getPrimeiraFatura(),
                compra.getUltimaFatura());
    }
}
