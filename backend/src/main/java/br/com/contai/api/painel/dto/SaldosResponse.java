package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.SaldosDto;
import br.com.contai.domain.painel.model.SaldoPrevisto;

/**
 * Despesas e faturas vêm negativas, como no resto da API. {@code rendimentoInvestido} é nulo se nenhum produto ativo tem
 * valor informado, e {@code previsto}, em mês passado.
 */
public record SaldosResponse(
        String mes,
        String saldoAtual,
        String totalInvestido,
        String rendimentoInvestido,
        boolean temInvestimentos,
        Previsto previsto) {

    public record Previsto(String saldo, String receitas, String despesas, String faturas) {

        static Previsto de(SaldoPrevisto previsto) {
            if (previsto == null) {
                return null;
            }
            return new Previsto(
                    ValorMonetario.escrever(previsto.saldo()),
                    ValorMonetario.escrever(previsto.receitas()),
                    ValorMonetario.escrever(previsto.despesas()),
                    ValorMonetario.escrever(previsto.faturas()));
        }
    }

    public static SaldosResponse de(SaldosDto saldos) {
        return new SaldosResponse(
                saldos.mes().toString(),
                ValorMonetario.escrever(saldos.saldoAtual()),
                ValorMonetario.escrever(saldos.totalInvestido()),
                ValorMonetario.escrever(saldos.rendimentoInvestido()),
                saldos.temInvestimentos(),
                Previsto.de(saldos.previsto()));
    }
}
