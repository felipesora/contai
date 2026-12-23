package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.dto.InvestimentoDto;
import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Um produto. {@code tipo} é o texto livre (CDB, Tesouro), e não o tipo da conta. {@code rendimento}, {@code
 * rendimentoPercentual} e {@code atualizadoEm} são nulos enquanto nenhum valor foi informado.
 */
public record InvestimentoResponse(
        UUID id,
        String nome,
        String tipo,
        String instituicao,
        String valorAtual,
        String aplicado,
        String resgatado,
        String rendimento,
        String rendimentoPercentual,
        LocalDate atualizadoEm,
        String aplicadoInicial,
        LocalDate dataReferencia,
        boolean arquivado) {

    public static InvestimentoResponse de(InvestimentoDto produto) {
        NumerosDoInvestimento numeros = produto.numeros();
        return new InvestimentoResponse(
                produto.id(),
                produto.nome(),
                produto.tipo(),
                produto.instituicao(),
                ValorMonetario.escrever(numeros.valorAtual()),
                ValorMonetario.escrever(numeros.aplicado()),
                ValorMonetario.escrever(numeros.resgatado()),
                ValorMonetario.escrever(numeros.rendimento()),
                percentual(numeros),
                produto.atualizadoEm(),
                ValorMonetario.escrever(produto.aplicadoInicial()),
                produto.dataReferencia(),
                produto.arquivado());
    }

    /** Com uma casa ("3.9"), e não com as duas do dinheiro. */
    static String percentual(NumerosDoInvestimento numeros) {
        BigDecimal percentual = numeros.rendimentoPercentual();
        return percentual == null ? null : percentual.toPlainString();
    }
}
