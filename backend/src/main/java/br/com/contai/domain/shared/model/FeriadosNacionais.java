package br.com.contai.domain.shared.model;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

/**
 * Feriados nacionais calculados no código (ADR 0025). Carnaval e Corpus Christi não entram: não são feriados
 * nacionais, só dias sem banco (ver {@link DiasUteis}).
 */
public final class FeriadosNacionais {

    // 20/11 só é feriado nacional desde 2024; o cálculo serve para datas futuras e não trata anos anteriores.
    private static final Set<MonthDay> DATAS_FIXAS = Set.of(
            MonthDay.of(1, 1),
            MonthDay.of(4, 21),
            MonthDay.of(5, 1),
            MonthDay.of(9, 7),
            MonthDay.of(10, 12),
            MonthDay.of(11, 2),
            MonthDay.of(11, 15),
            MonthDay.of(11, 20),
            MonthDay.of(12, 25));

    private FeriadosNacionais() {}

    public static boolean isFeriado(LocalDate data) {
        return DATAS_FIXAS.contains(MonthDay.from(data)) || data.equals(sextaFeiraSanta(data.getYear()));
    }

    public static LocalDate sextaFeiraSanta(int ano) {
        return pascoa(ano).minusDays(2);
    }

    /** Domingo de Páscoa pelo algoritmo gregoriano anônimo de Meeus/Jones/Butcher. */
    public static LocalDate pascoa(int ano) {
        int a = ano % 19;
        int b = ano / 100;
        int c = ano % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int dia = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(ano, mes, dia);
    }
}
