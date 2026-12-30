package br.com.contai.domain.painel.model;

import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A compra no cartão, em uma ou mais vezes, antes de ser avaliada.
 *
 * @param parcelas em ordem
 * @param movimentos todos os do saldo com esta compra dentro das faturas, e não só os dela: um crédito de estorno pode
 *     abater a parcela, e por isso ela não é somada por fora
 */
public record FormaNoCartao(List<Parcela> parcelas, List<Movimento> movimentos) {

    /**
     * @param fatura o mês de referência. Vale ele, e não o do vencimento, porque um ajuste ou feriado pode deixar duas
     *     faturas vencendo no mesmo mês
     * @param valor positivo
     */
    public record Parcela(YearMonth fatura, LocalDate vencimento, BigDecimal valor) {}

    public FormaNoCartao {
        parcelas = List.copyOf(parcelas);
        movimentos = List.copyOf(movimentos);
    }

    public static List<Parcela> parcelasDe(Compra compra, CicloDoCartao ciclo) {
        List<Parcela> parcelas = new ArrayList<>();
        for (int numero = 1; numero <= compra.getParcelas(); numero++) {
            YearMonth fatura = compra.getPrimeiraFatura().plusMonths(numero - 1L);
            parcelas.add(new Parcela(
                    fatura,
                    ciclo.datasDe(fatura).vencimento(),
                    compra.valorDaParcela(numero).negate()));
        }
        return parcelas;
    }

    public LocalDate ultimoVencimento() {
        return parcelas.getLast().vencimento();
    }
}
