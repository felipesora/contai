package br.com.contai.application.lancamento.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListarLancamentosUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.clock);
    private final ListarLancamentosUseCase listar =
            new ListarLancamentosUseCase(cenario.contasDoUsuario, cenario.lancamentos);

    @Test
    void trazSoOsLancamentosDoMesEmOrdemDeData() {
        UUID conta = cenario.conta("Nubank", "4100.00");
        criar.executar(
                conta, TipoLancamento.DESPESA, new BigDecimal("-20.00"), LocalDate.of(2026, 12, 20), "Farmácia", false);
        criar.executar(
                conta, TipoLancamento.RECEITA, new BigDecimal("4000.00"), LocalDate.of(2026, 12, 5), "Salário", false);
        criar.executar(
                conta, TipoLancamento.DESPESA, new BigDecimal("-90.00"), LocalDate.of(2027, 1, 2), "Janeiro", false);

        List<LancamentoDto> dezembro = listar.executar(conta, YearMonth.of(2026, 12));

        assertThat(dezembro)
                .extracting(LancamentoDto::tipo)
                .containsExactly(TipoLancamento.SALDO_INICIAL, TipoLancamento.RECEITA, TipoLancamento.DESPESA);
        assertThat(dezembro.get(0).valor()).isEqualByComparingTo("100.00");
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> listar.executar(contaDaBia, YearMonth.of(2026, 12)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
