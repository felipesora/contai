package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * O tipo não muda. {@code categoriaId} ausente ou nulo tira a categoria. Sem {@code mesFatura}, a fatura volta a ser a
 * da data: para manter a que a pessoa escolheu, mande a atual.
 */
public record EditarCompraRequest(
        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull Integer parcelas,
        @NotNull LocalDate data,
        @Size(max = 255) String descricao,
        UUID categoriaId,
        YearMonth mesFatura) {}
