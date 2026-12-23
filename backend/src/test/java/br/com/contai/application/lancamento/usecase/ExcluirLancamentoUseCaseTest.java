package br.com.contai.application.lancamento.usecase;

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

class ExcluirLancamentoUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final LancamentosDoUsuario lancamentosDoUsuario =
            new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado);
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final ExcluirLancamentoUseCase excluir = new ExcluirLancamentoUseCase(
            lancamentosDoUsuario, cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador);

    @Test
    void excluirLancamentoIncluidoRecalculaESaldoContinuaOInformado() {
        UUID conta = cenario.conta("Nubank", "4100.00");
        UUID salario = criar.executar(
                        conta,
                        TipoLancamento.RECEITA,
                        new BigDecimal("4000.00"),
                        LocalDate.of(2026, 12, 5),
                        null,
                        null,
                        false)
                .id();

        excluir.executar(salario);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(HOJE);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }

    @Test
    void excluirLancamentoPosteriorDevolveOSaldo() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID despesa = criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, null, false)
                .id();
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");

        excluir.executar(despesa);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }

    @Test
    void saldoInicialNaoEExcluido() {
        UUID conta = cenario.conta("Nubank", "100.00");

        assertThatThrownBy(() -> excluir.executar(cenario.saldoInicial(conta).getId()))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void linhaDeTransferenciaNaoEExcluidaSozinha() {
        UUID nubank = cenario.conta("Nubank", "100.00", DIA_10);
        UUID inter = cenario.conta("Inter", "0.00", DIA_10);
        UUID saida = new CriarTransferenciaUseCase(
                        cenario.contasDoUsuario,
                        cenario.lancamentos,
                        cenario.recalculador,
                        cenario.calendario,
                        cenario.clock)
                .executar(nubank, inter, BigDecimal.TEN, HOJE, null, false, false)
                .saida()
                .id();

        assertThatThrownBy(() -> excluir.executar(saida)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("90.00");
    }

    @Test
    void lancamentoDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00", DIA_10);
        UUID lancamentoDaBia = criar.executar(
                        contaDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false)
                .id();
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> excluir.executar(lancamentoDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.lancamentosDaConta(contaDaBia)).hasSize(2);
    }

    /** É como a pessoa conserta o que lançou antes da ADR 0030. A receita é anterior à referência: recalcula. */
    @Test
    void receitaAntigaEmContaDeInvestimentoPodeSerExcluida() {
        UUID conta = cenario.conta("CDB", "4100.00");
        UUID rendimento = criar.executar(
                        conta,
                        TipoLancamento.RECEITA,
                        new BigDecimal("100.00"),
                        LocalDate.of(2026, 12, 5),
                        null,
                        null,
                        false)
                .id();
        cenario.virarInvestimento(conta);
        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4000.00");

        excluir.executar(rendimento);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }
}
