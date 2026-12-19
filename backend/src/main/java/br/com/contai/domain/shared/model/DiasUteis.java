package br.com.contai.domain.shared.model;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Responde se um dia é dia de banco e se conta como dia útil (ADR 0025). Para receita, só domingo e feriado
 * nacional deixam de contar: sábado, Carnaval e Corpus Christi contam, mesmo sem banco. Para despesa, dia útil
 * é dia de banco.
 */
public final class DiasUteis {

    private DiasUteis() {}

    public static boolean isDiaDeBanco(LocalDate data) {
        return !isFimDeSemana(data) && !FeriadosNacionais.isFeriado(data) && !isSemBancoSemSerFeriado(data);
    }

    public static boolean contaComoDiaUtil(LocalDate data, TipoMovimento tipo) {
        return switch (tipo) {
            case DESPESA -> isDiaDeBanco(data);
            case RECEITA -> data.getDayOfWeek() != DayOfWeek.SUNDAY && !FeriadosNacionais.isFeriado(data);
        };
    }

    private static boolean isFimDeSemana(LocalDate data) {
        DayOfWeek dia = data.getDayOfWeek();
        return dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY;
    }

    // Carnaval (segunda e terça) e Corpus Christi
    private static boolean isSemBancoSemSerFeriado(LocalDate data) {
        LocalDate pascoa = FeriadosNacionais.pascoa(data.getYear());
        return data.equals(pascoa.minusDays(48))
                || data.equals(pascoa.minusDays(47))
                || data.equals(pascoa.plusDays(60));
    }
}
