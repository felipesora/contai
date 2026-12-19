package br.com.contai.application.categoria.dto;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Total de uma categoria no mês, com sinal como o lançamento (ADR 0022): despesa negativa, receita positiva.
 * {@code categoria} nula é o "Sem categoria" daquele tipo.
 */
public record TotalDoMesDto(CategoriaDoTotal categoria, TipoCategoria tipo, BigDecimal total) {

    public record CategoriaDoTotal(UUID id, String nome, boolean arquivada) {

        public static CategoriaDoTotal de(Categoria categoria) {
            return new CategoriaDoTotal(categoria.getId(), categoria.getNome(), categoria.isArquivada());
        }
    }
}
