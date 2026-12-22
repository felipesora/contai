package br.com.contai.api.fatura.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.fatura.dto.ParceladasDto;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** Os valores são negativos, como os das compras. A que termina antes vem primeiro. */
public record ParceladasResponse(String totalRestante, List<Item> compras) {

    /**
     * {@code valorDaCompra} é o total, e {@code valorRestante}, só o que falta pagar. {@code proximaFatura} é o mês da
     * primeira parcela que falta, e {@code ultimaFatura}, o mês em que a compra termina.
     */
    public record Item(
            UUID compraId,
            String descricao,
            LocalDate data,
            Categoria categoria,
            String valorDaCompra,
            int parcelas,
            int parcelasRestantes,
            String valorRestante,
            YearMonth proximaFatura,
            String valorDaProximaParcela,
            YearMonth ultimaFatura) {

        static Item de(ParceladasDto.Item item) {
            return new Item(
                    item.compraId(),
                    item.descricao(),
                    item.data(),
                    Categoria.de(item.categoria()),
                    ValorMonetario.escrever(item.valorDaCompra()),
                    item.parcelas(),
                    item.parcelasRestantes(),
                    ValorMonetario.escrever(item.valorRestante()),
                    item.proximaFatura(),
                    ValorMonetario.escrever(item.valorDaProximaParcela()),
                    item.ultimaFatura());
        }
    }

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        static Categoria de(ParceladasDto.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.id(), categoria.nome());
        }
    }

    public static ParceladasResponse de(ParceladasDto parceladas) {
        return new ParceladasResponse(
                ValorMonetario.escrever(parceladas.totalRestante()),
                parceladas.compras().stream().map(Item::de).toList());
    }
}
