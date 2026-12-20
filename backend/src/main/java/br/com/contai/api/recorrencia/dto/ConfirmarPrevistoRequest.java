package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.UUID;

/**
 * O que a pessoa confere antes de confirmar. {@code contaId} ou {@code cartaoId}: um dos dois. {@code
 * incluidoNoSaldoInicial} só vale para a conta.
 *
 * <p>Valor, data e conta ou cartão já vêm preenchidos pela tela com os do previsto e podem ser corrigidos. Com sinal,
 * como no lançamento (ADR 0022). É {@code Boolean} pelo mesmo motivo do {@code CriarLancamentoRequest}: o Jackson 3
 * recusa campo primitivo ausente.
 */
public record ConfirmarPrevistoRequest(
        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,
        UUID contaId,
        UUID cartaoId,
        Boolean incluidoNoSaldoInicial) {

    public boolean incluido() {
        return Boolean.TRUE.equals(incluidoNoSaldoInicial);
    }
}
