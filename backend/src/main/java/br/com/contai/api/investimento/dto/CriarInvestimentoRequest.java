package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** Um, e só um, entre {@code jaAplicado} e {@code aplicacao}. */
public record CriarInvestimentoRequest(
        @NotBlank @Size(max = 100) String nome,

        @NotBlank @Size(max = 100) String tipo,

        @Size(max = 100) String instituicao,

        @Valid JaAplicado jaAplicado,

        @Valid Aplicacao aplicacao) {

    /** {@code valorHoje} é opcional. */
    public record JaAplicado(
            @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String aplicado,

            @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valorHoje) {}

    /** {@code incluidoNoSaldoDaConta}: se o saldo informado da conta já não tinha esse dinheiro. Sem o campo, não. */
    public record Aplicacao(
            @NotNull UUID contaId,

            @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valor,

            @NotNull LocalDate data,
            Boolean incluidoNoSaldoDaConta) {

        public boolean incluido() {
            return Boolean.TRUE.equals(incluidoNoSaldoDaConta);
        }
    }

    @AssertTrue(message = "Informe jaAplicado ou aplicacao, e só um dos dois.")
    public boolean isSoUmaForma() {
        return (jaAplicado == null) != (aplicacao == null);
    }
}
