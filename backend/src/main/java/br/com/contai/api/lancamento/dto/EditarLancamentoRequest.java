package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Conta e tipo não mudam na edição. Sem {@code incluidoNoSaldoInicial}, vale não. {@code categoriaId} ausente ou
 * nulo tira a categoria: para mantê-la, mande o id atual.
 */
public record EditarLancamentoRequest(
        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,
        @Size(max = 255) String descricao,
        UUID categoriaId,
        Boolean incluidoNoSaldoInicial) {

    public boolean incluido() {
        return Boolean.TRUE.equals(incluidoNoSaldoInicial);
    }
}
