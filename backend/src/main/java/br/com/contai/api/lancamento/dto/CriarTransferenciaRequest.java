package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** {@code valor} é positivo: o quanto sai da origem e entra no destino. O sinal das duas linhas vem do sistema. */
public record CriarTransferenciaRequest(
        @NotNull UUID contaOrigemId,
        @NotNull UUID contaDestinoId,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,
        @Size(max = 255) String descricao) {}
