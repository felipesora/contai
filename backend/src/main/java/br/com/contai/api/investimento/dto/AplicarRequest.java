package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** {@code incluidoNoSaldoDaConta} é só da conta comum, de onde o dinheiro sai. Sem o campo, vale não. */
public record AplicarRequest(
        @NotNull UUID contaId,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,

        @Size(max = 255) String descricao,

        Boolean incluidoNoSaldoDaConta) {

    public boolean incluido() {
        return Boolean.TRUE.equals(incluidoNoSaldoDaConta);
    }
}
