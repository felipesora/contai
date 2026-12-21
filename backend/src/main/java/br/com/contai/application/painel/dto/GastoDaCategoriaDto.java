package br.com.contai.application.painel.dto;

import br.com.contai.domain.categoria.model.Categoria;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Quanto foi gasto numa categoria no mês, já pago e ainda previsto. Os dois são positivos, como as despesas da issue
 * #184; um estorno maior que as compras deixa negativo. {@code categoria} nula é o "Sem categoria".
 */
public record GastoDaCategoriaDto(CategoriaDoGasto categoria, BigDecimal pago, BigDecimal previsto) {

    public BigDecimal total() {
        return pago.add(previsto);
    }

    public record CategoriaDoGasto(UUID id, String nome) {

        public static CategoriaDoGasto de(Categoria categoria) {
            return new CategoriaDoGasto(categoria.getId(), categoria.getNome());
        }
    }
}
