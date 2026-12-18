package br.com.contai.api.categoria.dto;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.util.UUID;

public record CategoriaResponse(UUID id, String nome, TipoCategoria tipo, boolean arquivada) {

    public static CategoriaResponse de(CategoriaDto categoria) {
        return new CategoriaResponse(categoria.id(), categoria.nome(), categoria.tipo(), categoria.arquivada());
    }
}
