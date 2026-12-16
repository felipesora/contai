package br.com.contai.api.conta.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.conta.model.TipoConta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code saldoDeHoje} é quanto a pessoa tem na conta hoje; vira o saldo informado (ADR 0022). */
public record CriarContaRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull TipoConta tipo,
        @Size(max = 100) String instituicao,
        @Size(max = 100) String produto,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String saldoDeHoje) {}
