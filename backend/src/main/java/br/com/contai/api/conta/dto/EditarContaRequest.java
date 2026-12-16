package br.com.contai.api.conta.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** O tipo não muda depois de criada a conta, e o saldo tem rota própria ({@code /saldo-hoje}). */
public record EditarContaRequest(
        @NotBlank @Size(max = 100) String nome,
        @Size(max = 100) String instituicao,
        @Size(max = 100) String produto) {}
