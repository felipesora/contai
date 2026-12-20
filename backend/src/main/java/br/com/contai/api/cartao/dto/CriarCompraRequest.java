package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.cartao.model.TipoCompra;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * {@code valor} é o total, e não o da parcela, com sinal: compra negativa, estorno positivo. O estorno tem sempre 1
 * parcela. {@code descricao} e {@code categoriaId} são opcionais. Sem {@code mesFatura}, o app escolhe pela data.
 */
public record CriarCompraRequest(
        @NotNull TipoCompra tipo,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        @NotNull Integer parcelas,
        @NotNull LocalDate data,
        @Size(max = 255) String descricao,
        UUID categoriaId,
        YearMonth mesFatura) {}
