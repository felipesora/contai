package br.com.contai.domain.painel.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Hoje é 05/01/2027, e a conta mais antiga é de muito antes: o período é de 07/10/2026 a 04/01/2027, 90 dias. */
class GastoDoDiaADiaTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 1, 5);
    private static final LocalDate ONTEM = HOJE.minusDays(1);
    private static final LocalDate HA_90_DIAS = HOJE.minusDays(90);
    private static final Instant AGORA = Instant.parse("2027-01-05T15:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();

    private final List<Lancamento> lancamentos = new ArrayList<>();
    private final List<Compra> compras = new ArrayList<>();
    private final List<Ocorrencia> ocorrencias = new ArrayList<>();
    private LocalDate primeiraConta = LocalDate.of(2026, 1, 1);

    // ---------- o que entra ----------

    @Test
    void despesasEComprasEntramEEstornoAbate() {
        lancamento(TipoLancamento.DESPESA, "-100.00", ONTEM);
        compra("-50.00", 1, 0, ONTEM, "Mercado", false);
        compra("20.00", 1, 0, ONTEM, null, false);

        assertThat(calcular().total()).isEqualByComparingTo("130.00");
    }

    @Test
    void compraComFaturaEscolhidaEntra() {
        compra("-50.00", 1, 0, ONTEM, "Mercado", true);

        assertThat(calcular().total()).isEqualByComparingTo("50.00");
    }

    @Test
    void estornosMaioresQueAsDespesasDaoZeroENuncaNegativo() {
        lancamento(TipoLancamento.DESPESA, "-100.00", ONTEM);
        compra("300.00", 1, 0, ONTEM, null, false);

        assertThat(calcular().total()).isEqualByComparingTo("0");
    }

    // ---------- o que fica de fora ----------

    @ParameterizedTest
    @EnumSource(value = TipoLancamento.class, mode = EnumSource.Mode.EXCLUDE, names = "DESPESA")
    void outrosTiposDeLancamentoFicamDeFora(TipoLancamento tipo) {
        lancamento(tipo, "-100.00", ONTEM);

        assertThat(calcular().total()).isEqualByComparingTo("0");
    }

    @Test
    void osQueConfirmaramUmaRecorrenciaFicamDeFora() {
        UUID aluguel = lancamento(TipoLancamento.DESPESA, "-800.00", ONTEM);
        UUID streaming = compra("-40.00", 1, 0, ONTEM, "Streaming", false);
        ocorrencia(aluguel, null);
        ocorrencia(null, streaming);
        ocorrencia(null, null);
        lancamento(TipoLancamento.DESPESA, "-10.00", ONTEM);

        assertThat(calcular().total()).isEqualByComparingTo("10.00");
    }

    @Test
    void compraParceladaFicaDeForaTambemNaUltimaParcela() {
        compra("-900.00", 3, 0, ONTEM, "Celular", false);
        compra("-300.00", 1, 2, ONTEM, "Geladeira", true);

        assertThat(calcular().total()).isEqualByComparingTo("0");
    }

    @Test
    void valorInicialDoCartaoFicaDeForaSoComAFaturaEscolhida() {
        compra("-1500.00", 1, 0, ONTEM, Compra.DESCRICAO_DO_VALOR_INICIAL, true);
        assertThat(calcular().total()).isEqualByComparingTo("0");

        // Alguém que digitou a mesma descrição numa compra comum
        compra("-15.00", 1, 0, ONTEM, Compra.DESCRICAO_DO_VALOR_INICIAL, false);
        assertThat(calcular().total()).isEqualByComparingTo("15.00");
    }

    // ---------- período ----------

    @Test
    void periodoVaiDe90DiasAtrasAteOntem() {
        for (LocalDate dia : List.of(HA_90_DIAS.minusDays(1), HA_90_DIAS, ONTEM, HOJE)) {
            lancamento(TipoLancamento.DESPESA, "-1.00", dia);
            compra("-10.00", 1, 0, dia, null, false);
        }

        GastoDoDiaADia gasto = calcular();

        assertThat(gasto.total()).isEqualByComparingTo("22.00");
        assertThat(gasto.dias()).isEqualTo(90);
    }

    @Test
    void contaMaisNovaQue90DiasEncurtaOPeriodo() {
        primeiraConta = HOJE.minusDays(40);
        lancamento(TipoLancamento.DESPESA, "-400.00", primeiraConta);
        lancamento(TipoLancamento.DESPESA, "-999.00", primeiraConta.minusDays(1));

        GastoDoDiaADia gasto = calcular();

        assertThat(gasto.dias()).isEqualTo(40);
        assertThat(gasto.porDia()).isEqualByComparingTo("10");
        // 10 × 365 ÷ 12 = 304,1666...
        assertThat(gasto.porMes()).isEqualByComparingTo("304.17");
    }

    private GastoDoDiaADia calcular() {
        return GastoDoDiaADia.calcular(lancamentos, compras, ocorrencias, primeiraConta, HOJE);
    }

    private UUID lancamento(TipoLancamento tipo, String valor, LocalDate data) {
        UUID id = UUID.randomUUID();
        lancamentos.add(Lancamento.reconstituir(
                id, USUARIO, UUID.randomUUID(), tipo, new BigDecimal(valor), data, null, null, null, false, AGORA));
        return id;
    }

    private UUID compra(
            String valor, int parcelas, int anteriores, LocalDate data, String descricao, boolean escolhida) {
        UUID id = UUID.randomUUID();
        BigDecimal reais = new BigDecimal(valor);
        compras.add(Compra.reconstituir(
                id,
                USUARIO,
                UUID.randomUUID(),
                reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO,
                reais,
                parcelas,
                anteriores,
                data,
                descricao,
                null,
                YearMonth.from(data),
                escolhida,
                AGORA));
        return id;
    }

    private void ocorrencia(UUID lancamentoId, UUID compraId) {
        Ocorrencia ocorrencia = Ocorrencia.nova(USUARIO, UUID.randomUUID(), YearMonth.from(ONTEM), Clock.systemUTC());
        if (lancamentoId != null) {
            ocorrencia.confirmar(lancamentoId);
        }
        if (compraId != null) {
            ocorrencia.confirmarComCompra(compraId);
        }
        ocorrencias.add(ocorrencia);
    }
}
