package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** {@code valor} é quanto caiu na conta. Com {@code total}, o produto fica zerado; sem o campo, vale não. */
public record ResgatarRequest(
        @NotNull UUID contaId,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,

        @Size(max = 255) String descricao,

        Boolean incluidoNoSaldoDaConta,

        Boolean total) {

    public boolean incluido() {
        return Boolean.TRUE.equals(incluidoNoSaldoDaConta);
    }

    public boolean resgatouTudo() {
        return Boolean.TRUE.equals(total);
    }
}
