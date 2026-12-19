package br.com.contai.api.categoria.dto;

import br.com.contai.domain.categoria.model.TipoCategoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CriarCategoriaRequest(
        @NotBlank @Size(max = 100) String nome, @NotNull TipoCategoria tipo) {}
