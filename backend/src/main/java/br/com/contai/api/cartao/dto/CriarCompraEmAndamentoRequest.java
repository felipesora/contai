package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.domain.cartao.model.ParceladaInformada;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.YearMonth;
import java.util.UUID;

/**
 * A compra parcelada inteira, como a pessoa lembra dela: o app calcula o que falta. {@code valorTotal} é negativo.
 * {@code pagas} conta só as das faturas anteriores à atual, e {@code faturaAtualIncluida} diz se a parcela da atual já
 * está no app. {@code faturaAtual} é a que a tela mostrou: se ela já fechou, responde 422. {@code descricao} e
 * {@code categoriaId} são opcionais.
 */
public record CriarCompraEmAndamentoRequest(
        @Size(max = 255) String descricao,
        UUID categoriaId,

        @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String valorTotal,

        @NotNull Integer parcelas,
        @NotNull Integer pagas,
        @NotNull Boolean faturaAtualIncluida,
        @NotNull YearMonth faturaAtual) {

    public ParceladaInformada informada() {
        return new ParceladaInformada(
                ValorMonetario.ler(valorTotal), parcelas, pagas, faturaAtualIncluida, faturaAtual);
    }
}
