package br.com.contai.domain.painel.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * O saldo no fim de cada dia, de hoje até o fim do horizonte (ADR 0031). O gasto do dia a dia é descontado a partir de
 * amanhã: o de hoje pode já ter sido registrado.
 */
public final class ProjecaoDeSaldo {

    /** Casas da sobra por dia antes de arredondar. Mais que as do {@link GastoDoDiaADia}, para as duas se compararem. */
    private static final int CASAS_DA_SOBRA = 30;

    /** @param valor sem arredondar */
    public record SaldoNoDia(LocalDate data, BigDecimal valor) {}

    /** @param valor sem arredondar, e negativo se a conta já fica negativa sem o gasto do dia a dia */
    public record Sobra(BigDecimal valor, LocalDate ate) {}

    private final LocalDate hoje;
    private final BigDecimal gastoPorDia;
    /** Sem o gasto do dia a dia. A posição é a quantidade de dias a partir de hoje. */
    private final BigDecimal[] saldos;

    /**
     * @param movimentos com data de hoje em diante; os que passam de {@code fim} são ignorados
     * @param gastoPorDia positivo, ou zero se ainda não se conhece
     */
    public ProjecaoDeSaldo(
            BigDecimal saldoAtual, List<Movimento> movimentos, BigDecimal gastoPorDia, LocalDate hoje, LocalDate fim) {
        this.hoje = hoje;
        this.gastoPorDia = gastoPorDia;
        BigDecimal[] doDia = new BigDecimal[dias(fim) + 1];
        for (Movimento movimento : movimentos) {
            if (movimento.data().isAfter(fim)) {
                continue;
            }
            int dia = dias(movimento.data());
            doDia[dia] = doDia[dia] == null ? movimento.valor() : doDia[dia].add(movimento.valor());
        }
        this.saldos = new BigDecimal[doDia.length];
        BigDecimal saldo = saldoAtual;
        for (int dia = 0; dia < doDia.length; dia++) {
            saldo = doDia[dia] == null ? saldo : saldo.add(doDia[dia]);
            saldos[dia] = saldo;
        }
    }

    /** O menor de todo o horizonte. No empate, o dia mais tarde. */
    public SaldoNoDia menorSaldo() {
        return menorEntre(0, saldos.length - 1);
    }

    /**
     * O maior gasto por dia que não deixa a conta negativa, contando de amanhã. No empate, o dia mais cedo, que é até
     * quando esse gasto precisa ser respeitado.
     */
    public Sobra sobraPorDia() {
        Sobra menor = null;
        for (int dia = 1; dia < saldos.length; dia++) {
            BigDecimal sobra = saldos[dia].divide(BigDecimal.valueOf(dia), CASAS_DA_SOBRA, RoundingMode.FLOOR);
            if (menor == null || sobra.compareTo(menor.valor()) < 0) {
                menor = new Sobra(sobra, hoje.plusDays(dia));
            }
        }
        return menor;
    }

    /**
     * O primeiro dia, de amanhã até {@code ultimo}, em que dá para tirar o valor sem o saldo ficar negativo dali até o
     * fim do horizonte. Nulo se não houver.
     */
    public LocalDate primeiroDiaQueCabe(BigDecimal valor, LocalDate ultimo) {
        LocalDate primeiro = null;
        // De trás para frente: o dia serve se ele e todos os seguintes aguentam. Ao achar um que não, os antes não
        // servem
        for (int dia = saldos.length - 1; dia >= 1 && saldoEm(dia).compareTo(valor) >= 0; dia--) {
            LocalDate data = hoje.plusDays(dia);
            if (!data.isAfter(ultimo)) {
                primeiro = data;
            }
        }
        return primeiro;
    }

    /** O menor saldo de cada mês, a partir do atual, só dos meses que terminam dentro do horizonte. */
    public List<SaldoNoDia> menorDeCadaMes(int meses) {
        List<SaldoNoDia> menores = new ArrayList<>();
        YearMonth atual = YearMonth.from(hoje);
        for (int i = 0; i < meses; i++) {
            YearMonth mes = atual.plusMonths(i);
            int ultimo = dias(mes.atEndOfMonth());
            if (ultimo >= saldos.length) {
                break;
            }
            menores.add(menorEntre(Math.max(0, dias(mes.atDay(1))), ultimo));
        }
        return menores;
    }

    private SaldoNoDia menorEntre(int primeiro, int ultimo) {
        int menor = primeiro;
        for (int dia = primeiro + 1; dia <= ultimo; dia++) {
            if (saldoEm(dia).compareTo(saldoEm(menor)) <= 0) {
                menor = dia;
            }
        }
        return new SaldoNoDia(hoje.plusDays(menor), saldoEm(menor));
    }

    private BigDecimal saldoEm(int dia) {
        return saldos[dia].subtract(gastoPorDia.multiply(BigDecimal.valueOf(dia)));
    }

    private int dias(LocalDate data) {
        return (int) ChronoUnit.DAYS.between(hoje, data);
    }
}
