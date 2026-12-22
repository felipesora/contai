package br.com.contai.application.painel.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.painel.dto.MesDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.model.Transferencia;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Hoje é 14/12/2026 (CenarioContas). As contas são criadas hoje, e os lançamentos, em dezembro e em novembro. */
class MesesDoPainelUseCaseTest {

    private static final Year ANO = Year.of(2026);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final LocalDate EM_NOVEMBRO = LocalDate.of(2026, 11, 20);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID corrente = cenario.conta("Nubank", "3000.00");
    private final UUID poupanca = cenario.conta("Poupança", "1000.00");
    private final UUID reserva = cenario.contaDeInvestimento("Reserva", "10000.00");
    private final UUID tesouro = cenario.contaDeInvestimento("Tesouro", "0.00");

    private final MesesDoPainelUseCase meses =
            new MesesDoPainelUseCase(cenario.lancamentos, cenario.usuarioLogado, cenario.calendario);

    private void lancar(UUID conta, TipoLancamento tipo, String valor, LocalDate data) {
        cenario.lancamentos.salvar(Lancamento.criar(
                cenario.ana, conta, tipo, new BigDecimal(valor), data, "Teste", null, false, HOJE, cenario.clock));
    }

    private void pagarFatura(String valor, LocalDate data) {
        cenario.lancamentos.salvar(Lancamento.criarPagamentoDeFatura(
                cenario.ana, corrente, new BigDecimal(valor), data, "Fatura", false, HOJE, cenario.clock));
    }

    private void transferir(UUID origem, UUID destino, String valor, LocalDate data) {
        Transferencia t = Transferencia.criar(
                cenario.ana, origem, destino, new BigDecimal(valor), data, "Teste", false, false, HOJE, cenario.clock);
        cenario.lancamentos.salvar(t.saida());
        cenario.lancamentos.salvar(t.entrada());
    }

    private static MesDto doMes(List<MesDto> meses, YearMonth mes) {
        return meses.get(mes.getMonthValue() - 1);
    }

    private static MesDto mes(YearMonth mes, String receitas, String despesas, String investimentos) {
        return new MesDto(mes, new BigDecimal(receitas), new BigDecimal(despesas), new BigDecimal(investimentos));
    }

    @Test
    void somaReceitasDespesasEPagamentoDeFaturaComDespesaPositiva() {
        lancar(corrente, TipoLancamento.RECEITA, "5000.00", HOJE);
        lancar(corrente, TipoLancamento.DESPESA, "-1200.00", HOJE);
        lancar(poupanca, TipoLancamento.DESPESA, "-300.00", DEZEMBRO.atDay(1));
        pagarFatura("-700.00", HOJE);

        assertThat(doMes(meses.executar(ANO), DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "5000.00", "2200.00", "0.00"));
    }

    @Test
    void saldoInicialNaoEReceitaNemInvestimento() {
        assertThat(doMes(meses.executar(ANO), DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "0.00", "0.00", "0.00"));
    }

    @Test
    void soInvestimentoDeContaComumParaInvestimentoConta() {
        transferir(corrente, reserva, "500.00", HOJE);
        transferir(reserva, corrente, "800.00", HOJE);
        transferir(corrente, poupanca, "100.00", HOJE);
        transferir(reserva, tesouro, "200.00", HOJE);

        assertThat(doMes(meses.executar(ANO), DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "0.00", "0.00", "500.00"));
    }

    @Test
    void cadaValorFicaNoMesDaData() {
        lancar(corrente, TipoLancamento.RECEITA, "100.00", EM_NOVEMBRO);
        transferir(poupanca, reserva, "50.00", EM_NOVEMBRO);
        lancar(corrente, TipoLancamento.RECEITA, "200.00", HOJE);

        List<MesDto> doAno = meses.executar(ANO);

        assertThat(doMes(doAno, NOVEMBRO)).isEqualTo(mes(NOVEMBRO, "100.00", "0.00", "50.00"));
        assertThat(doMes(doAno, DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "200.00", "0.00", "0.00"));
    }

    @Test
    void comHojeEmDezembroOAnoTodoJaAconteceu() {
        List<MesDto> doAno = meses.executar(ANO);

        assertThat(doAno).hasSize(12);
        assertThat(doAno).extracting(MesDto::mes).first().isEqualTo(YearMonth.of(2026, 1));
        assertThat(doAno).extracting(MesDto::mes).last().isEqualTo(DEZEMBRO);
        assertThat(doAno).allSatisfy(m -> assertThat(m.receitas()).isEqualByComparingTo("0.00"));
        assertThat(doAno).allSatisfy(m -> assertThat(m.investimentos()).isEqualByComparingTo("0.00"));
    }

    @Test
    void comHojeEmJaneiroSoJaneiroTemValor() {
        Clock emJaneiro =
                Clock.fixed(LocalDate.of(2027, 1, 10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        MesesDoPainelUseCase emJaneiroDe2027 =
                new MesesDoPainelUseCase(cenario.lancamentos, cenario.usuarioLogado, new Calendario(emJaneiro));

        List<MesDto> doAno = emJaneiroDe2027.executar(Year.of(2027));

        assertThat(doAno).hasSize(12);
        assertThat(doAno.get(0)).isEqualTo(mes(YearMonth.of(2027, 1), "0.00", "0.00", "0.00"));
        assertThat(doAno.subList(1, 12)).allSatisfy(m -> {
            assertThat(m.receitas()).isNull();
            assertThat(m.despesas()).isNull();
            assertThat(m.investimentos()).isNull();
        });
    }

    @Test
    void anoFuturoVemTodoNulo() {
        assertThat(meses.executar(Year.of(2027)))
                .hasSize(12)
                .allSatisfy(m -> assertThat(m.receitas()).isNull());
    }

    @Test
    void contaArquivadaConta() {
        lancar(poupanca, TipoLancamento.DESPESA, "-40.00", HOJE);
        transferir(poupanca, reserva, "60.00", HOJE);
        Conta arquivada = cenario.contas.guardada(poupanca).orElseThrow();
        arquivada.arquivar();
        cenario.contas.salvar(arquivada);

        assertThat(doMes(meses.executar(ANO), DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "0.00", "40.00", "60.00"));
    }

    @Test
    void nadaDeOutroUsuario() {
        lancar(corrente, TipoLancamento.RECEITA, "5000.00", HOJE);

        cenario.entrarComo(cenario.bia);

        assertThat(doMes(meses.executar(ANO), DEZEMBRO)).isEqualTo(mes(DEZEMBRO, "0.00", "0.00", "0.00"));
    }
}
