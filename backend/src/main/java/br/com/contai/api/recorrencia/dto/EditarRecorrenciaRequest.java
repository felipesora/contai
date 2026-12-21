package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.shared.dto.RegraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * {@code contaId} ou {@code cartaoId}: um dos dois. Dá para trocar a conta por um cartão e o contrário.
 *
 * <p>Só os campos que mudam. Tipo, frequência, mês do ano e início não mudam: se vierem no JSON, são ignorados. O
 * fim muda só ao encerrar. {@code categoriaId} ausente ou nulo tira a categoria: para mantê-la, mande o id atual.
 */
public record EditarRecorrenciaRequest(
        @NotBlank @Size(max = 100) String nome,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valor,

        UUID contaId,
        UUID cartaoId,
        UUID categoriaId,
        @NotNull @Valid RegraRequest regra) {}
