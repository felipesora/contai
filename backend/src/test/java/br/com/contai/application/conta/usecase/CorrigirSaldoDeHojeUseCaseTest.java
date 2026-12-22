package br.com.contai.application.conta.usecase;

import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CorrigirSaldoDeHojeUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CorrigirSaldoDeHojeUseCase corrigir = new CorrigirSaldoDeHojeUseCase(
            cenario.contasDoUsuario, cenario.contas, cenario.lancamentos, cenario.recalculador, cenario.calendario);
    private final CriarLancamentoUseCase criarLancamento = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final CriarTransferenciaUseCase criarTransferencia = new CriarTransferenciaUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, cenario.clock);

    @Test
    void oSaldoAtualPassaASerOValorCorrigido() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        despesa(conta, "-50.00", LocalDate.of(2026, 12, 12), false);

        ContaDto corrigida = corrigir.executar(conta, new BigDecimal("900.00"));

        assertThat(corrigida.saldoAtual()).isEqualByComparingTo("900.00");
        assertThat(corrigida.dataReferencia()).isEqualTo(HOJE);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("900.00");
        // A despesa de 12/12 agora é anterior à referência: entra no saldo informado
        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("950.00");
    }

    /** Roteiro do bug 1 da issue #110. */
    @Test
    void despesaDeHojeComRespostaNaoNaoEDescontadaDeNovoNaCorrecao() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID despesa = despesa(conta, "-100.00", HOJE, false);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("900.00");

        ContaDto corrigida = corrigir.executar(conta, new BigDecimal("850.00"));

        assertThat(corrigida.saldoAtual()).isEqualByComparingTo("850.00");
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("850.00");
        assertThat(guardado(despesa).isIncluidoNoSaldoInicial()).isTrue();
        assertThat(cenario.saldoInicial(conta).isIncluidoNoSaldoInicial()).isFalse();
    }

    @Test
    void contaCriadaAntesTambemIncluiOsLancamentosDeHoje() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        despesa(conta, "-100.00", HOJE, false);
        despesa(conta, "-20.00", LocalDate.of(2026, 12, 12), false);

        corrigir.executar(conta, new BigDecimal("850.00"));

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("850.00");
    }

    @Test
    void transferenciaDeHojeSoMudaALinhaDaContaCorrigida() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "500.00");
        criarTransferencia.executar(nubank, inter, new BigDecimal("100.00"), HOJE, null, false, false);
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("900.00");
        assertThat(cenario.saldo(inter)).isEqualByComparingTo("600.00");

        corrigir.executar(nubank, new BigDecimal("850.00"));

        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("850.00");
        assertThat(cenario.saldo(inter)).isEqualByComparingTo("600.00");
        assertThat(linhaDeTransferencia(nubank).isIncluidoNoSaldoInicial()).isTrue();
        assertThat(linhaDeTransferencia(inter).isIncluidoNoSaldoInicial()).isFalse();
    }

    @Test
    void lancamentoCriadoDepoisDaCorrecaoComRespostaNaoMudaOSaldo() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        despesa(conta, "-100.00", HOJE, false);
        corrigir.executar(conta, new BigDecimal("850.00"));

        UUID depois = despesa(conta, "-30.00", HOJE, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("820.00");
        assertThat(guardado(depois).isIncluidoNoSaldoInicial()).isFalse();
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        UUID despesaDaBia = despesa(contaDaBia, "-5.00", HOJE, false);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> corrigir.executar(contaDaBia, BigDecimal.ONE))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.saldo(contaDaBia)).isEqualByComparingTo("5.00");
        assertThat(cenario.lancamentos
                        .buscarPorId(despesaDaBia, cenario.bia)
                        .orElseThrow()
                        .isIncluidoNoSaldoInicial())
                .isFalse();
    }

    private UUID despesa(UUID conta, String valor, LocalDate data, boolean incluidoNoSaldoInicial) {
        return criarLancamento
                .executar(
                        conta, TipoLancamento.DESPESA, new BigDecimal(valor), data, null, null, incluidoNoSaldoInicial)
                .id();
    }

    private Lancamento guardado(UUID lancamentoId) {
        return cenario.lancamentos.buscarPorId(lancamentoId, cenario.ana).orElseThrow();
    }

    private Lancamento linhaDeTransferencia(UUID conta) {
        return cenario.lancamentosDaConta(conta).stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA)
                .findFirst()
                .orElseThrow();
    }
}
