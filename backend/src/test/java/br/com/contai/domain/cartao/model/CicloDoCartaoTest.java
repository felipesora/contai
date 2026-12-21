package br.com.contai.domain.cartao.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CicloDoCartaoTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final CicloDoCartao fecha5Vence10 = ciclo(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));

    @ParameterizedTest(name = "fecha {0} {1}, vence {2} {3}, fatura {4}: {5} e {6}")
    @CsvSource({
        "DIA_FIXO,    5, DIA_FIXO, 10, 2026-12, 2026-12-07, 2026-12-10",
        "DIA_FIXO,    5, DIA_FIXO, 10, 2027-01, 2027-01-05, 2027-01-11",
        "DIA_FIXO,    5, DIA_FIXO, 10, 2027-02, 2027-02-05, 2027-02-10",
        "DIA_FIXO,   28, DIA_FIXO,  5, 2027-01, 2026-12-28, 2027-01-05",
        "DIA_FIXO,   28, DIA_FIXO,  5, 2027-02, 2027-01-28, 2027-02-05",
        "DIA_FIXO,   28, DIA_FIXO,  5, 2027-03, 2027-03-01, 2027-03-05",
        "ULTIMO_DIA,   , DIA_FIXO, 10, 2027-01, 2026-12-31, 2027-01-11",
        "ULTIMO_DIA,   , DIA_FIXO, 10, 2027-02, 2027-02-01, 2027-02-10",
        "DIA_UTIL,    5, DIA_UTIL, 10, 2027-01, 2027-01-08, 2027-01-15",
        "DIA_FIXO,    9, DIA_FIXO, 10, 2027-01, 2027-01-11, 2027-01-11"
    })
    void calculaAsDatasDaTabela(
            TipoRegraDeData fechaTipo,
            Integer fecha,
            TipoRegraDeData venceTipo,
            Integer vence,
            YearMonth mes,
            LocalDate fechamento,
            LocalDate vencimento) {
        CicloDoCartao ciclo = ciclo(new RegraDeData(fechaTipo, fecha), new RegraDeData(venceTipo, vence));

        assertThat(ciclo.datasDe(mes)).isEqualTo(new DatasDaFatura(fechamento, vencimento));
    }

    @ParameterizedTest(name = "fecha {0}, vence {1}: compra em {2} cai em {3}")
    @CsvSource({
        " 5, 10, 2026-12-06, 2026-12",
        " 5, 10, 2026-12-07, 2027-01",
        " 5, 10, 2027-01-04, 2027-01",
        " 5, 10, 2027-01-05, 2027-02",
        "28,  5, 2026-12-27, 2027-01",
        "28,  5, 2026-12-28, 2027-02",
        "28,  5, 2027-02-28, 2027-03",
        "28,  5, 2027-03-01, 2027-04"
    })
    void achaAFaturaDaCompra(int fecha, int vence, LocalDate compra, YearMonth fatura) {
        CicloDoCartao ciclo = ciclo(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));

        assertThat(ciclo.faturaDe(compra)).isEqualTo(fatura);
    }

    @ParameterizedTest(name = "fecha {0}, vence {1}, hoje {2}: de {3} a {4}")
    @CsvSource({
        " 5, 10, 2026-12-06, 2026-12, 2026-12",
        " 5, 10, 2026-12-07, 2026-12, 2027-01",
        " 5, 10, 2026-12-10, 2026-12, 2027-01",
        " 5, 10, 2026-12-11, 2027-01, 2027-01",
        "10, 17, 2026-12-14, 2026-12, 2027-01",
        " 1, 31, 2027-02-01, 2027-01, 2027-03"
    })
    void listaDaFechadaQueAindaNaoVenceuAteAAberta(
            int fecha, int vence, LocalDate hoje, YearMonth primeira, YearMonth aberta) {
        CicloDoCartao ciclo = ciclo(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
        List<YearMonth> esperadas = new ArrayList<>();
        for (YearMonth mes = primeira; !mes.isAfter(aberta); mes = mes.plusMonths(1)) {
            esperadas.add(mes);
        }

        assertThat(ciclo.faturasAVencer(hoje)).isEqualTo(esperadas);
    }

    @Test
    void ajusteValeNoLugarDaDataCalculadaSoNaqueleMes() {
        LocalDate fechamento = LocalDate.of(2027, 1, 8);
        LocalDate vencimento = LocalDate.of(2027, 1, 15);
        CicloDoCartao ciclo = comAjuste(JANEIRO, new AjusteDeDatas(fechamento, vencimento));

        assertThat(ciclo.datasDe(JANEIRO)).isEqualTo(new DatasDaFatura(fechamento, vencimento));
        assertThat(ciclo.datasDe(DEZEMBRO)).isEqualTo(fecha5Vence10.datasDe(DEZEMBRO));
        assertThat(ciclo.datasDe(FEVEREIRO)).isEqualTo(fecha5Vence10.datasDe(FEVEREIRO));
    }

    @Test
    void ajustarSoUmaDataMantemAOutraPelaRegra() {
        LocalDate dia8 = LocalDate.of(2027, 1, 8);
        CicloDoCartao soFechamento = comAjuste(JANEIRO, new AjusteDeDatas(dia8, null));
        CicloDoCartao soVencimento = comAjuste(JANEIRO, new AjusteDeDatas(null, dia8));

        assertThat(soFechamento.datasDe(JANEIRO)).isEqualTo(new DatasDaFatura(dia8, LocalDate.of(2027, 1, 11)));
        assertThat(soVencimento.datasDe(JANEIRO)).isEqualTo(new DatasDaFatura(LocalDate.of(2027, 1, 5), dia8));
    }

    @Test
    void fechamentoAjustadoMudaAFaturaDaCompra() {
        LocalDate dia8 = LocalDate.of(2027, 1, 8);
        CicloDoCartao ciclo = comAjuste(JANEIRO, new AjusteDeDatas(dia8, null));

        assertThat(ciclo.faturaDe(LocalDate.of(2027, 1, 7))).isEqualTo(JANEIRO);
        assertThat(ciclo.faturaDe(dia8)).isEqualTo(FEVEREIRO);
    }

    @Test
    void achaAFaturaMesmoComFechamentosAjustadosParaMesesDepois() {
        AjusteDeDatas dezembro = new AjusteDeDatas(LocalDate.of(2027, 2, 2), LocalDate.of(2027, 2, 3));
        AjusteDeDatas janeiro = new AjusteDeDatas(LocalDate.of(2027, 2, 3), LocalDate.of(2027, 2, 4));
        Map<YearMonth, AjusteDeDatas> ajustes = Map.of(DEZEMBRO, dezembro, JANEIRO, janeiro);
        CicloDoCartao ciclo = new CicloDoCartao(fecha5Vence10.regras(), ajustes);

        assertThat(ciclo.faturaDe(LocalDate.of(2027, 2, 1))).isEqualTo(DEZEMBRO);
        assertThat(ciclo.faturaDe(LocalDate.of(2027, 2, 2))).isEqualTo(JANEIRO);
        assertThat(ciclo.faturaDe(LocalDate.of(2027, 2, 3))).isEqualTo(FEVEREIRO);
    }

    @Test
    void fechamentoNuncaPassaDoVencimentoENuncaSaiDeOrdem() {
        List<String> erros = new ArrayList<>();
        for (RegrasDoCartao regras : todasAsRegrasValidas()) {
            CicloDoCartao ciclo = CicloDoCartao.semAjustes(regras);
            LocalDate anterior = ciclo.datasDe(YearMonth.of(2025, 12)).fechamento();
            for (YearMonth mes = YearMonth.of(2026, 1); mes.getYear() <= 2035; mes = mes.plusMonths(1)) {
                DatasDaFatura datas = ciclo.datasDe(mes);
                if (datas.fechamento().isAfter(datas.vencimento())) {
                    erros.add(regras + " em " + mes + ": fecha depois de vencer, " + datas);
                }
                if (!datas.fechamento().isAfter(anterior)) {
                    erros.add(regras + " em " + mes + ": fecha antes da fatura anterior, " + datas);
                }
                anterior = datas.fechamento();
            }
        }

        assertThat(erros).isEmpty();
    }

    /** 31 dias fixos e o último dia entre si, e 15 dias úteis entre si, sem os pares no mesmo dia. */
    private static List<RegrasDoCartao> todasAsRegrasValidas() {
        List<RegraDeData> diasDoMes = new ArrayList<>();
        List<RegraDeData> diasUteis = new ArrayList<>();
        for (int dia = 1; dia <= 31; dia++) {
            diasDoMes.add(RegraDeData.diaFixo(dia));
        }
        for (int dia = 1; dia <= 15; dia++) {
            diasUteis.add(RegraDeData.diaUtil(dia));
        }
        List<RegrasDoCartao> todas = new ArrayList<>();
        for (List<RegraDeData> regras : List.of(diasDoMes, diasUteis)) {
            for (RegraDeData fechamento : regras) {
                for (RegraDeData vencimento : regras) {
                    if (!fechamento.equals(vencimento)) {
                        todas.add(new RegrasDoCartao(fechamento, vencimento));
                    }
                }
            }
        }
        // O último dia vale 31, então não faz par com o dia fixo 31
        for (RegraDeData regra : diasDoMes.subList(0, 30)) {
            todas.add(new RegrasDoCartao(regra, RegraDeData.ultimoDia()));
            todas.add(new RegrasDoCartao(RegraDeData.ultimoDia(), regra));
        }
        return todas;
    }

    private static CicloDoCartao ciclo(RegraDeData fechamento, RegraDeData vencimento) {
        return CicloDoCartao.semAjustes(new RegrasDoCartao(fechamento, vencimento));
    }

    private CicloDoCartao comAjuste(YearMonth mes, AjusteDeDatas ajuste) {
        return new CicloDoCartao(fecha5Vence10.regras(), Map.of(mes, ajuste));
    }
}
