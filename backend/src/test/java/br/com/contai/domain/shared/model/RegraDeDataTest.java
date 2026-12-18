package br.com.contai.domain.shared.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RegraDeDataTest {

    @ParameterizedTest(name = "{0} {1} em {2} ({3}): achado {4}, final {5}")
    @CsvSource({
        "DIA_UTIL,    5, 2027-01, RECEITA, 2027-01-07, 2027-01-07",
        "DIA_UTIL,    5, 2027-01, DESPESA, 2027-01-08, 2027-01-08",
        "DIA_UTIL,   10, 2027-01, DESPESA, 2027-01-15, 2027-01-15",
        "DIA_UTIL,    5, 2027-06, RECEITA, 2027-06-05, 2027-06-04",
        "DIA_UTIL,    7, 2027-02, RECEITA, 2027-02-08, 2027-02-05",
        "DIA_UTIL,    6, 2027-02, DESPESA, 2027-02-10, 2027-02-10",
        "DIA_FIXO,   10, 2027-01, DESPESA, 2027-01-10, 2027-01-11",
        "DIA_FIXO,    8, 2027-02, DESPESA, 2027-02-08, 2027-02-10",
        "DIA_FIXO,   27, 2027-05, DESPESA, 2027-05-27, 2027-05-28",
        "DIA_FIXO,   26, 2027-03, DESPESA, 2027-03-26, 2027-03-29",
        "DIA_FIXO,   25, 2027-12, RECEITA, 2027-12-25, 2027-12-24",
        "DIA_FIXO,   31, 2027-02, DESPESA, 2027-02-28, 2027-03-01",
        "DIA_FIXO,   31, 2028-02, DESPESA, 2028-02-29, 2028-03-01",
        "DIA_FIXO,   31, 2027-01, DESPESA, 2027-01-31, 2027-02-01",
        "DIA_FIXO,    1, 2027-01, RECEITA, 2027-01-01, 2026-12-31",
        "DIA_FIXO,    1, 2027-01, DESPESA, 2027-01-01, 2027-01-04",
        "ULTIMO_DIA,   , 2027-01, RECEITA, 2027-01-31, 2027-01-29",
        "ULTIMO_DIA,   , 2027-11, DESPESA, 2027-11-30, 2027-11-30"
    })
    void calculaADataDaTabela(
            TipoRegraDeData tipo,
            Integer numero,
            YearMonth mes,
            TipoMovimento movimento,
            LocalDate achado,
            LocalDate esperada) {
        RegraDeData regra = new RegraDeData(tipo, numero);

        assertThat(regra.diaAchado(mes, movimento)).isEqualTo(achado);
        assertThat(regra.dataEm(mes, movimento)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{0} {1}: {2}")
    @CsvSource(
            delimiter = '|',
            value = {
                "DIA_FIXO   |  0 | O dia fixo deve ser de 1 a 31.",
                "DIA_FIXO   | 32 | O dia fixo deve ser de 1 a 31.",
                "DIA_UTIL   |  0 | O dia útil deve ser de 1 a 15.",
                "DIA_UTIL   | 16 | O dia útil deve ser de 1 a 15.",
                "DIA_FIXO   |    | Informe o dia.",
                "DIA_UTIL   |    | Informe o dia.",
                "ULTIMO_DIA |  5 | O último dia do mês não tem número.",
                "           |  5 | Informe o tipo da regra de data."
            })
    void recusaRegraInvalida(TipoRegraDeData tipo, Integer numero, String mensagem) {
        assertThatThrownBy(() -> new RegraDeData(tipo, numero))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }

    @Test
    void de2026a2050ADataFinalESempreDiaDeBancoEODiaAchadoFicaNoMes() {
        List<RegraDeData> regras = new ArrayList<>();
        for (int dia = 1; dia <= 31; dia++) {
            regras.add(RegraDeData.diaFixo(dia));
        }
        for (int n = 1; n <= 15; n++) {
            regras.add(RegraDeData.diaUtil(n));
        }
        regras.add(RegraDeData.ultimoDia());

        for (YearMonth mes = YearMonth.of(2026, 1); !mes.isAfter(YearMonth.of(2050, 12)); mes = mes.plusMonths(1)) {
            for (TipoMovimento movimento : TipoMovimento.values()) {
                for (RegraDeData regra : regras) {
                    assertThat(YearMonth.from(regra.diaAchado(mes, movimento)))
                            .as("%s em %s (%s)", regra, mes, movimento)
                            .isEqualTo(mes);
                    assertThat(DiasUteis.isDiaDeBanco(regra.dataEm(mes, movimento)))
                            .as("%s em %s (%s)", regra, mes, movimento)
                            .isTrue();
                }
            }
        }
    }

    @Test
    void regrasIguaisSaoIguais() {
        assertThat(RegraDeData.diaUtil(5))
                .isEqualTo(new RegraDeData(TipoRegraDeData.DIA_UTIL, 5))
                .hasSameHashCodeAs(new RegraDeData(TipoRegraDeData.DIA_UTIL, 5))
                .isNotEqualTo(RegraDeData.diaFixo(5));
        assertThat(RegraDeData.ultimoDia()).isEqualTo(new RegraDeData(TipoRegraDeData.ULTIMO_DIA, null));
    }
}
