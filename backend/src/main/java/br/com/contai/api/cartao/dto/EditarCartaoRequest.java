package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.RegraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** Tudo pode mudar. {@code limite} ausente ou nulo tira o limite. */
public record EditarCartaoRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull @Valid RegraRequest fechamento,
        @NotNull @Valid RegraRequest vencimento,
        @NotNull UUID contaId,

        @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String limite) {

    public RegrasDoCartao regras() {
        return new RegrasDoCartao(fechamento.paraDominio(), vencimento.paraDominio());
    }

    public BigDecimal limiteOuNulo() {
        return limite == null ? null : ValorMonetario.ler(limite);
    }
}
