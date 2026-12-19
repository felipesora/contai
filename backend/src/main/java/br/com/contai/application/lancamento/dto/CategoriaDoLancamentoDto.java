package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.categoria.model.Categoria;
import java.util.UUID;

/** A categoria de uma receita ou despesa, com o nome para a tela; pode estar arquivada. */
public record CategoriaDoLancamentoDto(UUID id, String nome) {

    public static CategoriaDoLancamentoDto de(Categoria categoria) {
        return categoria == null ? null : new CategoriaDoLancamentoDto(categoria.getId(), categoria.getNome());
    }
}
