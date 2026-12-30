package br.com.contai.domain.painel.model;

import br.com.contai.domain.painel.model.ProjecaoDeSaldo.SaldoNoDia;
import br.com.contai.domain.painel.model.ProjecaoDeSaldo.Sobra;
import java.math.BigDecimal;

/**
 * Uma forma de pagar já avaliada. Saldos e sobra vêm sem arredondar.
 *
 * @param parcelas 0 é à vista, saindo do saldo hoje; 1 é no cartão, em uma vez
 * @param valorDaPrimeiraParcela nulo à vista
 * @param valorDasDemais nulo à vista e em 1x
 * @param percentualDaRenda no mês mais pesado, com as parcelas que já existem; nulo à vista
 * @param impedimento o primeiro que falhou; nulo se a compra cabe
 * @param apertada cabe, mas com pouca folga no pior dia
 * @param conta para nas mesmas datas em todas as opções e também no dia mais apertado desta: o do menor saldo ou, sem
 *     conhecer o gasto do dia a dia e sem o impedimento {@code SALDO}, o da sobra
 */
public record OpcaoDePagamento(
        int parcelas,
        BigDecimal total,
        BigDecimal valorDaPrimeiraParcela,
        BigDecimal valorDasDemais,
        SaldoNoDia menorSaldo,
        Sobra sobraPorDia,
        BigDecimal percentualDaRenda,
        Impedimento impedimento,
        boolean apertada,
        ContaDaCompra conta) {

    /** Na ordem em que são testados. */
    public enum Impedimento {
        /** A conta ficaria negativa em algum dia. */
        SALDO,
        /** As parcelas passariam de {@link LimitesDaCompra#PERCENTUAL_MAXIMO_DA_RENDA} da renda em algum mês. */
        RENDA,
        /** O total passa do limite disponível no cartão. */
        LIMITE
    }

    public boolean cabe() {
        return impedimento == null;
    }

    public boolean cabeComFolga() {
        return cabe() && !apertada;
    }
}
