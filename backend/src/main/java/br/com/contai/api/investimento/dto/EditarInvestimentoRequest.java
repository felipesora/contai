package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code aplicadoInicial} é quanto já estava aplicado no cadastro. */
public record EditarInvestimentoRequest(
        @NotBlank @Size(max = 100) String nome,

        @NotBlank @Size(max = 100) String tipo,

        @Size(max = 100) String instituicao,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String aplicadoInicial) {}
