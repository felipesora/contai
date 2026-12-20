package br.com.contai.domain.cartao.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RegrasDoCartaoTest {

    @ParameterizedTest
    @CsvSource({
        "DIA_FIXO,    5, DIA_FIXO,   10, true",
        "DIA_FIXO,   28, DIA_FIXO,    5, false",
        "DIA_FIXO,   30, ULTIMO_DIA,   , true",
        "ULTIMO_DIA,   , DIA_FIXO,   10, false",
        "DIA_UTIL,    5, DIA_UTIL,   10, true",
        "DIA_UTIL,   10, DIA_UTIL,    5, false"
    })
    void dizSeFechaNoMesDoVencimento(
            TipoRegraDeData fechaTipo, Integer fecha, TipoRegraDeData venceTipo, Integer vence, boolean mesmoMes) {
        RegrasDoCartao regras = new RegrasDoCartao(regra(fechaTipo, fecha), regra(venceTipo, vence));

        assertThat(regras.fechaNoMesDoVencimento()).isEqualTo(mesmoMes);
    }

    @ParameterizedTest
    @CsvSource({
        "DIA_UTIL,    5, DIA_FIXO,   10",
        "DIA_FIXO,    5, DIA_UTIL,   10",
        "DIA_UTIL,    5, ULTIMO_DIA,   ",
        "ULTIMO_DIA,   , DIA_UTIL,   10"
    })
    void recusaMisturarDiaUtilComDiaDoMes(
            TipoRegraDeData fechaTipo, Integer fecha, TipoRegraDeData venceTipo, Integer vence) {
        assertThatThrownBy(() -> new RegrasDoCartao(regra(fechaTipo, fecha), regra(venceTipo, vence)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("os dois por dia útil ou os dois por dia do mês");
    }

    @ParameterizedTest
    @CsvSource({
        "DIA_FIXO,   10, DIA_FIXO,   10",
        "DIA_UTIL,    5, DIA_UTIL,    5",
        "ULTIMO_DIA,   , ULTIMO_DIA,   ",
        "DIA_FIXO,   31, ULTIMO_DIA,   "
    })
    void recusaFechamentoEVencimentoNoMesmoDia(
            TipoRegraDeData fechaTipo, Integer fecha, TipoRegraDeData venceTipo, Integer vence) {
        assertThatThrownBy(() -> new RegrasDoCartao(regra(fechaTipo, fecha), regra(venceTipo, vence)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("não podem ser no mesmo dia");
    }

    @Test
    void recusaRegraNaoInformada() {
        RegraDeData dia5 = RegraDeData.diaFixo(5);

        assertThatThrownBy(() -> new RegrasDoCartao(null, dia5)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> new RegrasDoCartao(dia5, null)).isInstanceOf(RegraDeNegocioException.class);
    }

    private static RegraDeData regra(TipoRegraDeData tipo, Integer numero) {
        return new RegraDeData(tipo, numero);
    }
}
