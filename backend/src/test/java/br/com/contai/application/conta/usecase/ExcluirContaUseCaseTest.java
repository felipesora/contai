package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExcluirContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ExcluirContaUseCase excluir =
            new ExcluirContaUseCase(cenario.contasDoUsuario, cenario.contas, cenario.lancamentos);

    @Test
    void contaSoComSaldoInicialEExcluidaJuntoComEle() {
        UUID conta = cenario.conta("Nubank", "100.00");

        excluir.executar(conta);

        assertThat(cenario.contas.guardada(conta)).isEmpty();
        assertThat(cenario.lancamentosDaConta(conta)).isEmpty();
    }

    @Test
    void contaComLancamentosNaoEExcluida() {
        UUID conta = cenario.conta("Nubank", "100.00");
        cenario.lancamentos.salvar(Lancamento.criar(
                cenario.ana,
                conta,
                TipoLancamento.DESPESA,
                new BigDecimal("-10.00"),
                HOJE,
                null,
                null,
                false,
                HOJE,
                cenario.clock));

        assertThatThrownBy(() -> excluir.executar(conta)).isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.contas.guardada(conta)).isPresent();
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(2);
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> excluir.executar(contaDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.contas.guardada(contaDaBia)).isPresent();
    }
}
