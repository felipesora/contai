package br.com.contai.api.fatura.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.UUID;

/**
 * {@code total} é o que a pessoa viu na tela, com o sinal da fatura, e serve só de conferência: o pagamento é sempre do
 * total. {@code incluidoNoSaldoInicial} só importa no dia da data de referência da conta; sem o campo, vale não.
 */
public record PagarFaturaRequest(
        @NotNull LocalDate data,
        @NotNull UUID contaId,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String total,

        Boolean incluidoNoSaldoInicial) {

    public boolean incluido() {
        return Boolean.TRUE.equals(incluidoNoSaldoInicial);
    }
}
