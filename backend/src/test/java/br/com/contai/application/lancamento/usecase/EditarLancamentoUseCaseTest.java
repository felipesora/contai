package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EditarLancamentoUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, cenario.clock);
    private final EditarLancamentoUseCase editar = new EditarLancamentoUseCase(
            new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado),
            cenario.contasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario);

    @Test
    void moverDeDepoisParaAntesDaReferenciaPassaAEstarNoSaldoInformado() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID despesa = criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, false)
                .id();
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");

        editar.executar(despesa, new BigDecimal("-50.00"), LocalDate.of(2026, 12, 8), null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void moverDeAntesParaDepoisDaReferenciaPassaAMudarOSaldo() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID salario = criar.executar(
                        conta,
                        TipoLancamento.RECEITA,
                        new BigDecimal("4000.00"),
                        LocalDate.of(2026, 12, 5),
                        null,
                        false)
                .id();

        editar.executar(salario, new BigDecimal("4000.00"), HOJE, null, false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(DIA_10);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("8100.00");
    }

    @Test
    void dataDeAmanhaERecusadaENadaMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        UUID despesa = criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, false)
                .id();

        assertThatThrownBy(() -> editar.executar(despesa, new BigDecimal("-50.00"), AMANHA, null, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");
        assertThat(cenario.lancamentos
                        .buscarPorId(despesa, cenario.ana)
                        .orElseThrow()
                        .getData())
                .isEqualTo(HOJE);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("950.00");
    }

    @Test
    void dataDeHojeEAceitaAs22hDeSaoPaulo() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        UUID despesa = criar.executar(
                        conta,
                        TipoLancamento.DESPESA,
                        new BigDecimal("-50.00"),
                        LocalDate.of(2026, 12, 12),
                        null,
                        false)
                .id();

        editar.executar(despesa, new BigDecimal("-80.00"), HOJE, null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("920.00");
    }

    @Test
    void saldoInicialNaoEEditado() {
        UUID conta = cenario.conta("Nubank", "100.00");
        UUID saldoInicial = cenario.saldoInicial(conta).getId();

        assertThatThrownBy(() -> editar.executar(saldoInicial, BigDecimal.ONE, HOJE, null, false))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    @Test
    void lancamentoDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00", DIA_10);
        UUID lancamentoDaBia = criar.executar(contaDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, false)
                .id();
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> editar.executar(lancamentoDaBia, BigDecimal.ONE, HOJE, null, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.saldo(contaDaBia)).isEqualByComparingTo("20.00");
    }
}
