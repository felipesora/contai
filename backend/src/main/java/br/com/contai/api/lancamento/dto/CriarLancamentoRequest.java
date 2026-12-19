package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Receita ou despesa. O valor tem sinal (ADR 0022): receita positiva, despesa negativa.
 * {@code incluidoNoSaldoInicial} só importa no dia da data de referência da conta; sem o campo, vale não.
 * É {@code Boolean} porque o Jackson 3 recusa campo primitivo ausente no JSON. {@code categoriaId} é opcional:
 * sem ele, o lançamento fica "Sem categoria" (ADR 0024).
 */
public record CriarLancamentoRequest(
        @NotNull UUID contaId,
        @NotNull TipoLancamento tipo,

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
