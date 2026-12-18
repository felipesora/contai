package br.com.contai.domain.shared.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class FeriadosNacionaisTest {

    @ParameterizedTest(name = "Páscoa de {0} é {1} e Sexta-feira Santa é {2}")
    @CsvSource({
        "2026, 2026-04-05, 2026-04-03",
        "2027, 2027-03-28, 2027-03-26",
        "2028, 2028-04-16, 2028-04-14",
        "2030, 2030-04-21, 2030-04-19",
        "2038, 2038-04-25, 2038-04-23"
    })
    void calculaPascoaESextaFeiraSanta(int ano, LocalDate pascoa, LocalDate sextaFeiraSanta) {
        assertThat(FeriadosNacionais.pascoa(ano)).isEqualTo(pascoa);
        assertThat(FeriadosNacionais.sextaFeiraSanta(ano)).isEqualTo(sextaFeiraSanta);
        assertThat(FeriadosNacionais.isFeriado(sextaFeiraSanta)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "2026-01-01",
                "2026-04-21",
                "2026-05-01",
                "2026-09-07",
                "2026-10-12",
                "2026-11-02",
                "2026-11-15",
                "2026-11-20",
                "2026-12-25"
            })
    void feriadoDeDataFixa(LocalDate data) {
        assertThat(FeriadosNacionais.isFeriado(data)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {2027, 2038})
    void feriadoDeDataFixaValeEmQualquerAno(int ano) {
        assertThat(FeriadosNacionais.isFeriado(LocalDate.of(ano, 9, 7))).isTrue();
        assertThat(FeriadosNacionais.isFeriado(LocalDate.of(ano, 11, 20))).isTrue();
    }

    @ParameterizedTest(name = "{0} não é feriado nacional")
    @ValueSource(
            strings = {
                // Carnaval e Corpus Christi
                "2026-02-16",
                "2026-02-17",
                "2026-06-04",
                "2027-02-08",
                "2027-02-09",
                "2027-05-27",
                "2028-02-28",
                "2028-02-29",
                "2028-06-15",
                "2030-03-04",
                "2030-03-05",
                "2030-06-20",
                "2038-03-08",
                "2038-03-09",
                "2038-06-24",
                // Quarta-feira de Cinzas, Páscoa, 24/12 e 31/12
                "2026-02-18",
                "2026-04-05",
                "2026-12-24",
                "2026-12-31"
            })
    void naoEFeriado(LocalDate data) {
        assertThat(FeriadosNacionais.isFeriado(data)).isFalse();
    }

    @Test
    void diaComumNaoEFeriado() {
        assertThat(FeriadosNacionais.isFeriado(LocalDate.of(2026, 12, 16))).isFalse();
    }
}
