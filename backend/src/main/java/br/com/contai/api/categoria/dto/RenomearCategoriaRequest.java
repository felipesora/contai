package br.com.contai.api.categoria.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Só o nome muda: o tipo é fixo desde a criação (ADR 0024). */
public record RenomearCategoriaRequest(
        @NotBlank @Size(max = 100) String nome) {}
