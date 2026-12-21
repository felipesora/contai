package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.RegraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.shared.model.TipoMovimento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.YearMonth;
import java.util.UUID;

/**
 * {@code contaId} ou {@code cartaoId}: um dos dois, e nunca os dois. No cartão, é sempre despesa.
 *
 * <p>O valor tem sinal, como no lançamento: receita positiva, despesa negativa. {@code inicio} e {@code fim} são meses
 * ({@code "2027-01"}); o fim é opcional e inclusivo. {@code mesDoAno} só na anual; {@code categoriaId} é opcional.
 */
public record CriarRecorrenciaRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull TipoMovimento tipo,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        UUID contaId,
        UUID cartaoId,
        UUID categoriaId,
        @NotNull Frequencia frequencia,
        Integer mesDoAno,
        @NotNull @Valid RegraRequest regra,
        @NotNull YearMonth inicio,
        YearMonth fim) {}
