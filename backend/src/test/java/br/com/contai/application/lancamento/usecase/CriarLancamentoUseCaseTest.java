package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CriarLancamentoUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, cenario.clock);

    @Test
    void exemploDoDocSalarioAnteriorNaoMudaOSaldoAtual() {
        UUID conta = cenario.conta("Nubank", "4100.00");

        criar.executar(
                conta, TipoLancamento.RECEITA, new BigDecimal("4000.00"), LocalDate.of(2026, 12, 5), "Salário", false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }

    @Test
    void lancamentoPosteriorMudaOSaldoAtual() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);

        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, "Mercado", false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");
    }

    @Test
    void noDiaDaReferenciaSegueARespostaDoUsuario() {
        UUID conta = cenario.conta("Nubank", "4100.00");

        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, "Já no saldo", true);
        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-30.00"), HOJE, "Ainda não", false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4070.00");
    }

    /** O relógio do cenário marca 22h de 14/12 em São Paulo, que já é 15/12 em UTC. */
    @Test
    void dataDeAmanhaERecusadaMesmoQuandoEmUtcJaEAmanha() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        assertThatThrownBy(() -> criar.executar(
                        conta, TipoLancamento.DESPESA, new BigDecimal("-300.00"), AMANHA, "Aluguel", false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("1000.00");
    }

    @Test
    void dataDeHojeEAceitaAs22hDeSaoPaulo() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        criar.executar(conta, TipoLancamento.RECEITA, new BigDecimal("50.00"), HOJE, null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("1050.00");
    }

    @Test
    void contaArquivadaNaoRecebeLancamento() {
        UUID conta = cenario.conta("Nubank", "100.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(conta);

        assertThatThrownBy(() -> criar.executar(conta, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, false))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> criar.executar(contaDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.lancamentosDaConta(contaDaBia)).hasSize(1);
    }
}
