package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.RegraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.ParcelaEmAndamento;
import br.com.contai.application.cartao.dto.ValorInicial;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * {@code contaId} é a conta que costuma pagar a fatura. {@code limite} é opcional. As duas listas também, e servem para
 * um cartão já em uso: {@code valoresIniciais} é quanto já tem em cada fatura que {@code GET /api/cartoes/datas}
 * devolve, e {@code parcelasEmAndamento}, o que falta de compras parceladas depois da fatura aberta.
 */
public record CriarCartaoRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull @Valid RegraRequest fechamento,
        @NotNull @Valid RegraRequest vencimento,
        @NotNull UUID contaId,

        @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
        String limite,

        List<@NotNull @Valid Inicial> valoresIniciais,
        List<@NotNull @Valid Parcela> parcelasEmAndamento) {

    /** Valor negativo, como o de uma compra. */
    public record Inicial(
            @NotNull YearMonth mesReferencia,

            @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valor) {}

    /** Valor negativo, como o de uma compra. {@code faltam} não conta a parcela da fatura aberta. */
    public record Parcela(
            @Size(max = 255) String descricao,

            @NotBlank @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valorDaParcela,

            @NotNull Integer faltam) {}

    public RegrasDoCartao regras() {
        return new RegrasDoCartao(fechamento.paraDominio(), vencimento.paraDominio());
    }

    public BigDecimal limiteOuNulo() {
        return limite == null ? null : ValorMonetario.ler(limite);
    }

    public List<ValorInicial> iniciais() {
        if (valoresIniciais == null) {
            return List.of();
        }
        return valoresIniciais.stream()
                .map(i -> new ValorInicial(i.mesReferencia(), ValorMonetario.ler(i.valor())))
                .toList();
    }

    public List<ParcelaEmAndamento> parcelas() {
        if (parcelasEmAndamento == null) {
            return List.of();
        }
        return parcelasEmAndamento.stream()
                .map(p -> new ParcelaEmAndamento(p.descricao(), ValorMonetario.ler(p.valorDaParcela()), p.faltam()))
                .toList();
    }
}
