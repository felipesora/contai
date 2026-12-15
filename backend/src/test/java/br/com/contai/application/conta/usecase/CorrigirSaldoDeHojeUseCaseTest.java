package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CorrigirSaldoDeHojeUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CorrigirSaldoDeHojeUseCase corrigir = new CorrigirSaldoDeHojeUseCase(
            cenario.contasDoUsuario, cenario.contas, cenario.recalculador, cenario.calendario);

    @Test
    void oSaldoAtualPassaASerOValorCorrigido() {
        UUID conta = contaCriadaAntesDeHojeComUmaDespesaDepois();

        ContaDto corrigida = corrigir.executar(conta, new BigDecimal("900.00"));

        assertThat(corrigida.saldoAtual()).isEqualByComparingTo("900.00");
        assertThat(corrigida.dataReferencia()).isEqualTo(HOJE);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("900.00");
        // A despesa de 12/12 agora é anterior à referência: entra no saldo informado
        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("950.00");
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> corrigir.executar(contaDaBia, BigDecimal.ONE))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.saldo(contaDaBia)).isEqualByComparingTo("10.00");
    }

    /** Conta informada em 10/12 com 1.000 e uma despesa de 50 em 12/12, depois da referência. */
    private UUID contaCriadaAntesDeHojeComUmaDespesaDepois() {
        Conta conta = Conta.criar(
                cenario.ana,
                "Nubank",
                TipoConta.CORRENTE,
                null,
                null,
                new BigDecimal("1000.00"),
                HOJE.minusDays(4),
                cenario.clock);
        cenario.contas.salvar(conta);
        cenario.lancamentos.salvar(Lancamento.criarSaldoInicial(
                cenario.ana, conta.getId(), new BigDecimal("1000.00"), HOJE.minusDays(4), cenario.clock));
        cenario.lancamentos.salvar(Lancamento.criar(
                cenario.ana,
                conta.getId(),
                TipoLancamento.DESPESA,
                new BigDecimal("-50.00"),
                HOJE.minusDays(2),
                "Mercado",
                false,
                cenario.clock));
        return conta.getId();
    }
}
