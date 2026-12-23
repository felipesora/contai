package br.com.contai.application.investimento.dto;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Um produto com os números calculados.
 *
 * @param tipo o texto livre de {@code conta.produto} (CDB, Tesouro), e não o TipoConta
 * @param atualizadoEm a data do último valor informado, ou nulo
 */
public record InvestimentoDto(
        UUID id,
        String nome,
        String tipo,
        String instituicao,
        NumerosDoInvestimento numeros,
        LocalDate atualizadoEm,
        BigDecimal aplicadoInicial,
        LocalDate dataReferencia,
        boolean arquivado) {

    public static InvestimentoDto de(Conta produto, CalculoDoProduto calculo) {
        return new InvestimentoDto(
                produto.getId(),
                produto.getNome(),
                produto.getProduto(),
                produto.getInstituicao(),
                calculo.numeros(),
                calculo.atualizadoEm(),
                calculo.aplicadoInicial(),
                produto.getDataReferencia(),
                produto.isArquivada());
    }
}
