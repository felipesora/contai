package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * As contas de origem e destino não mudam: para trocar, exclua e crie outra transferência. Sem {@code
 * incluidoNoSaldoDaOrigem} ou {@code incluidoNoSaldoDoDestino}, a resposta gravada naquela conta continua.
 */
public record EditarTransferenciaRequest(
        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,
        @Size(max = 255) String descricao,
        Boolean incluidoNoSaldoDaOrigem,
        Boolean incluidoNoSaldoDoDestino) {}
