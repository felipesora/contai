package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CriarContaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarContaUseCase criar = new CriarContaUseCase(
            cenario.contas, cenario.lancamentos, cenario.usuarioLogado, cenario.calendario, cenario.clock);

    @Test
    void criaAContaComOSaldoInicialIgualAoSaldoDeHoje() {
        ContaDto conta = criar.executar("Nubank", TipoConta.CORRENTE, "Nubank", new BigDecimal("4100.00"));

        Lancamento saldoInicial = cenario.saldoInicial(conta.id());
        assertThat(saldoInicial.getTipo()).isEqualTo(TipoLancamento.SALDO_INICIAL);
        assertThat(saldoInicial.getValor()).isEqualByComparingTo("4100.00");
        assertThat(saldoInicial.getUserId()).isEqualTo(cenario.ana);
        assertThat(conta.saldoAtual()).isEqualByComparingTo("4100.00");
        assertThat(cenario.contas.guardada(conta.id())).isPresent();
    }

    @Test
    void dataDeReferenciaEODiaDeHojeEmSaoPaulo() {
        ContaDto conta = criar.executar("Nubank", TipoConta.CORRENTE, null, BigDecimal.TEN);

        assertThat(conta.dataReferencia()).isEqualTo(HOJE);
        assertThat(cenario.saldoInicial(conta.id()).getData()).isEqualTo(HOJE);
    }

    @Test
    void contaInvalidaNaoGravaNada() {
        assertThatThrownBy(() -> criar.executar(" ", TipoConta.CORRENTE, "XP", BigDecimal.TEN))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(cenario.lancamentos.todos()).isEmpty();
    }

    @Test
    void investimentoSeCadastraNaTelaDele() {
        assertThatThrownBy(() -> criar.executar("Reserva", TipoConta.INVESTIMENTO, "XP", BigDecimal.TEN))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Cadastre investimentos na tela Investimentos.");

        assertThat(cenario.lancamentos.todos()).isEmpty();
    }
}
