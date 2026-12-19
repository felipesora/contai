package br.com.contai.application.categoria.dto;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.util.UUID;

public record CategoriaDto(UUID id, String nome, TipoCategoria tipo, boolean arquivada) {

    public static CategoriaDto de(Categoria categoria) {
        return new CategoriaDto(categoria.getId(), categoria.getNome(), categoria.getTipo(), categoria.isArquivada());
    }
}
