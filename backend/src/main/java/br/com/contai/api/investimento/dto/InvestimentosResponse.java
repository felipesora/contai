package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.dto.InvestimentosDto;
import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import java.util.List;

/** O total é só dos produtos da lista. */
public record InvestimentosResponse(Total total, List<InvestimentoResponse> produtos) {

    /** {@code rendimento} soma só os produtos com valor informado, e é nulo se nenhum tiver. */
    public record Total(
            String valorAtual, String aplicado, String resgatado, String rendimento, String rendimentoPercentual) {

        static Total de(NumerosDoInvestimento numeros) {
            return new Total(
                    ValorMonetario.escrever(numeros.valorAtual()),
                    ValorMonetario.escrever(numeros.aplicado()),
                    ValorMonetario.escrever(numeros.resgatado()),
                    ValorMonetario.escrever(numeros.rendimento()),
                    InvestimentoResponse.percentual(numeros));
        }
    }

    public static InvestimentosResponse de(InvestimentosDto investimentos) {
        return new InvestimentosResponse(
                Total.de(investimentos.total()),
                investimentos.produtos().stream().map(InvestimentoResponse::de).toList());
    }
}
