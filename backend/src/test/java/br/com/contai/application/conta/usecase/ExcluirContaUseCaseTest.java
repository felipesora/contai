package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExcluirContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ExcluirContaUseCase excluir = new ExcluirContaUseCase(
            cenario.contasDoUsuario, cenario.contas, cenario.lancamentos, cenario.recorrencias, cenario.cartoes);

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

    @Test
    void contaUsadaPorRecorrenciaE422MesmoSemLancamentos() {
        UUID conta = cenario.conta("Nubank", "100.00");
        recorrenciaUsando(conta, null, null);

        assertThatThrownBy(() -> excluir.executar(conta))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A conta é usada por uma recorrência e não pode ser excluída: arquive a conta.");
        assertThat(cenario.contas.guardada(conta)).isPresent();
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void contaUsadaPorRecorrenciaEncerradaTambemE422() {
        UUID conta = cenario.conta("Nubank", "100.00");
        recorrenciaUsando(conta, null, YearMonth.of(2026, 6));

        assertThatThrownBy(() -> excluir.executar(conta)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.contas.guardada(conta)).isPresent();
    }

    @Test
    void contaUsadaPorCartaoE422MesmoSemLancamentos() {
        UUID conta = cenario.conta("Nubank", "100.00");
        cenario.cartao("Nubank", conta);

        assertThatThrownBy(() -> excluir.executar(conta))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A conta é usada por um cartão e não pode ser excluída: arquive a conta.");
        assertThat(cenario.contas.guardada(conta)).isPresent();
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    /** Recorrência da Ana guardada direto no repositório, ativa ou encerrada: as duas impedem a exclusão. */
    private void recorrenciaUsando(UUID contaId, UUID categoriaId, YearMonth fim) {
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                contaId,
                null,
                categoriaId,
                "Aluguel",
                TipoMovimento.DESPESA,
                new BigDecimal("-1500.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(10),
                YearMonth.of(2026, 1),
                fim,
                Instant.parse("2026-01-01T12:00:00Z")));
    }
}
