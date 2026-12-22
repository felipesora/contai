package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.FaturaPrevistaDto;
import java.util.UUID;

/** Valores com o sinal das compras: negativo é o que a pessoa deve, positivo é crédito. */
public record FaturaPrevistaResponse(
        UUID cartaoId,
        String mesReferencia,
        String totalPrevisto,
        String totalDasRecorrencias,
        int quantidadeDeRecorrencias) {

    public static FaturaPrevistaResponse de(FaturaPrevistaDto fatura) {
        return new FaturaPrevistaResponse(
                fatura.cartaoId(),
                fatura.mesReferencia().toString(),
                ValorMonetario.escrever(fatura.totalPrevisto()),
                ValorMonetario.escrever(fatura.totalDasRecorrencias()),
                fatura.quantidadeDeRecorrencias());
    }
}
