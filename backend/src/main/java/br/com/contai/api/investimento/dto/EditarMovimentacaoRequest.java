package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** As contas não mudam. Sem {@code incluidoNoSaldoDaConta}, a resposta gravada continua. */
public record EditarMovimentacaoRequest(
        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull LocalDate data,

        @Size(max = 255) String descricao,

        Boolean incluidoNoSaldoDaConta) {}
