package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.LancamentosDeHojeDto;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LancamentosDeHojeUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final LancamentosDeHojeUseCase lancamentosDeHoje =
            new LancamentosDeHojeUseCase(cenario.contasDoUsuario, cenario.lancamentos, cenario.calendario);
    private final CorrigirSaldoDeHojeUseCase corrigir = new CorrigirSaldoDeHojeUseCase(
            cenario.contasDoUsuario, cenario.contas, cenario.lancamentos, cenario.recalculador, cenario.calendario);
    private final CriarLancamentoUseCase criarLancamento = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    /** Roteiro do bug 1 da issue #218: o freela de hoje já entrou numa correção e não conta de novo. */
    @Test
    void lancamentoJaIncluidoNumaCorrecaoAnteriorNaoConta() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        lancamento(conta, TipoLancamento.RECEITA, "500.00", HOJE);
        corrigir.executar(conta, new BigDecimal("1500.00"));
        lancamento(conta, TipoLancamento.DESPESA, "-1000.00", HOJE);
        lancamento(conta, TipoLancamento.DESPESA, "-650.00", HOJE);

        LancamentosDeHojeDto deHoje = lancamentosDeHoje.executar(conta);

        assertThat(deHoje.quantidade()).isEqualTo(2);
        assertThat(deHoje.total()).isEqualByComparingTo("-1650.00");
    }

    @Test
    void lancamentoDeOutroDiaNaoConta() {
        UUID conta = cenario.conta("Nubank", "1000.00", LocalDate.of(2026, 12, 10));
        lancamento(conta, TipoLancamento.DESPESA, "-20.00", LocalDate.of(2026, 12, 12));

        LancamentosDeHojeDto deHoje = lancamentosDeHoje.executar(conta);

        assertThat(deHoje.quantidade()).isZero();
        assertThat(deHoje.total()).isEqualByComparingTo("0");
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "100.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> lancamentosDeHoje.executar(contaDaBia))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    private void lancamento(UUID conta, TipoLancamento tipo, String valor, LocalDate data) {
        criarLancamento.executar(conta, tipo, new BigDecimal(valor), data, null, null, false);
    }
}
