package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.RegraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.dto.ParcelaEmAndamento;
import br.com.contai.application.cartao.dto.ParceladaDoCadastro;
import br.com.contai.application.cartao.dto.ValorInicial;
import br.com.contai.domain.cartao.model.ParceladaInformada;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * {@code contaId} é a conta que costuma pagar a fatura. {@code limite} é opcional. As duas listas também, e servem para
 * um cartão já em uso: {@code valoresIniciais} é quanto já tem em cada fatura que {@code GET /api/cartoes/datas}
 * devolve, e {@code parcelasEmAndamento}, as compras parceladas que a pessoa ainda está pagando.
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

    /**
     * Os campos de {@link CriarCompraEmAndamentoRequest}, sem a categoria. {@code valorDaParcela} e {@code faltam} são o
     * formato antigo, aceito até nenhuma tela o enviar mais (issue #276): {@code faltam} não conta a da fatura aberta.
     */
    public record Parcela(
            @Size(max = 255) String descricao,

            @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valorTotal,

            Integer parcelas,
            Integer pagas,
            Boolean faturaAtualIncluida,
            YearMonth faturaAtual,

            @Pattern(regexp = ValorMonetario.PADRAO, message = ValorMonetario.MENSAGEM)
            String valorDaParcela,

            Integer faltam) {

        @AssertTrue(message = "Informe valorTotal, parcelas, pagas, faturaAtualIncluida e faturaAtual.")
        public boolean isCompleta() {
            if (noFormatoAntigo()) {
                return valorDaParcela != null && faltam != null && valorTotal == null;
            }
            return Stream.of(valorTotal, parcelas, pagas, faturaAtualIncluida, faturaAtual)
                    .noneMatch(Objects::isNull);
        }

        boolean noFormatoAntigo() {
            return valorDaParcela != null || faltam != null;
        }
    }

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

    public List<ParceladaDoCadastro> parceladas() {
        return parcelas(false)
                .map(p -> new ParceladaDoCadastro(
                        p.descricao(),
                        new ParceladaInformada(
                                ValorMonetario.ler(p.valorTotal()),
                                p.parcelas(),
                                p.pagas(),
                                p.faturaAtualIncluida(),
                                p.faturaAtual())))
                .toList();
    }

    public List<ParcelaEmAndamento> parcelasNoFormatoAntigo() {
        return parcelas(true)
                .map(p -> new ParcelaEmAndamento(p.descricao(), ValorMonetario.ler(p.valorDaParcela()), p.faltam()))
                .toList();
    }

    private Stream<Parcela> parcelas(boolean formatoAntigo) {
        if (parcelasEmAndamento == null) {
            return Stream.empty();
        }
        return parcelasEmAndamento.stream().filter(p -> p.noFormatoAntigo() == formatoAntigo);
    }
}
