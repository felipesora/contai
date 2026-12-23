package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.domain.cartao.model.TipoCompra;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

public record CompraResponse(
        UUID id,
        UUID cartaoId,
        TipoCompra tipo,
        String valor,
        int parcelas,
        int parcelasAnteriores,
        LocalDate data,
        String descricao,
        Categoria categoria,
        YearMonth primeiraFatura,
        YearMonth ultimaFatura) {

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        static Categoria de(CompraDto.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.id(), categoria.nome());
        }
    }

    public static CompraResponse de(CompraDto compra) {
        return new CompraResponse(
                compra.id(),
                compra.cartaoId(),
                compra.tipo(),
                ValorMonetario.escrever(compra.valor()),
                compra.parcelas(),
                compra.parcelasAnteriores(),
                compra.data(),
                compra.descricao(),
                Categoria.de(compra.categoria()),
                compra.primeiraFatura(),
                compra.ultimaFatura());
    }
}
