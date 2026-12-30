package br.com.contai.domain.painel.model;

import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * O que entra e o que sai todo mês, pelas recorrências mensais que já começaram e não foram encerradas. As anuais ficam
 * de fora: entram na projeção, na data delas. Os dois valores são positivos.
 *
 * @param renda receitas em conta que entra no saldo
 * @param despesas despesas em conta que entra no saldo ou no cartão
 */
public record ContasFixas(BigDecimal renda, BigDecimal despesas) {

    public static ContasFixas calcular(List<Recorrencia> recorrencias, Set<UUID> contasDoSaldo, YearMonth mesAtual) {
        BigDecimal renda = BigDecimal.ZERO.setScale(2);
        BigDecimal despesas = BigDecimal.ZERO.setScale(2);
        for (Recorrencia recorrencia : recorrencias) {
            boolean vale = recorrencia.getFrequencia() == Frequencia.MENSAL
                    && !recorrencia.isEncerrada(mesAtual)
                    && !recorrencia.getInicio().isAfter(mesAtual)
                    && (recorrencia.isNoCartao() || contasDoSaldo.contains(recorrencia.getContaId()));
            if (!vale) {
                continue;
            }
            if (recorrencia.getTipo() == TipoMovimento.RECEITA) {
                renda = renda.add(recorrencia.getValor());
            } else {
                despesas = despesas.subtract(recorrencia.getValor());
            }
        }
        return new ContasFixas(renda, despesas);
    }
}
