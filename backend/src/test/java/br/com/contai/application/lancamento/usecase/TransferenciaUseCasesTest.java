package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.lancamento.dto.TransferenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Criar, editar e excluir transferência: as duas linhas sempre juntas, e o saldo das duas contas certo. */
class TransferenciaUseCasesTest {

    private final CenarioContas cenario = new CenarioContas();
    private final LancamentosDoUsuario lancamentosDoUsuario =
            new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado);
    private final CriarTransferenciaUseCase criar = new CriarTransferenciaUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, cenario.clock);
    private final EditarTransferenciaUseCase editar = new EditarTransferenciaUseCase(
            lancamentosDoUsuario,
            cenario.contasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario);
    private final ExcluirTransferenciaUseCase excluir = new ExcluirTransferenciaUseCase(
            lancamentosDoUsuario, cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador);

    private UUID nubank;
    private UUID inter;

    /** Saldos informados em 10/12: transferência de hoje fica depois da referência e muda os dois saldos. */
    @BeforeEach
    void contas() {
        nubank = cenario.conta("Nubank", "1000.00", DIA_10);
        inter = cenario.conta("Inter", "0.00", DIA_10);
    }

    private long linhasDeTransferencia() {
        return cenario.lancamentos.todos().stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA)
                .count();
    }

    @Nested
    class Criar {

        @Test
        void tiraDaOrigemEColocaNoDestino() {
            TransferenciaDto t = criar.executar(nubank, inter, new BigDecimal("300.00"), HOJE, "Reserva");

            assertThat(t.saida().transferenciaId()).isEqualTo(t.entrada().transferenciaId());
            assertThat(t.saida().outraConta().id()).isEqualTo(inter);
            assertThat(t.entrada().outraConta().nome()).isEqualTo("Nubank");
            assertThat(cenario.saldo(nubank)).isEqualByComparingTo("700.00");
            assertThat(cenario.saldo(inter)).isEqualByComparingTo("300.00");
        }

        @Test
        void transferenciaAntesDaReferenciaNaoMudaOsSaldosInformados() {
            criar.executar(nubank, inter, new BigDecimal("300.00"), LocalDate.of(2026, 12, 1), null);

            assertThat(cenario.saldo(nubank)).isEqualByComparingTo("1000.00");
            assertThat(cenario.saldo(inter)).isEqualByComparingTo("0.00");
            assertThat(linhasDeTransferencia()).isEqualTo(2);
        }

        /** O relógio do cenário marca 22h de 14/12 em São Paulo, que já é 15/12 em UTC. */
        @Test
        void dataDeAmanhaERecusadaENadaEGravado() {
            assertThatThrownBy(() -> criar.executar(nubank, inter, new BigDecimal("300.00"), AMANHA, null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
            assertThat(linhasDeTransferencia()).isZero();
            assertThat(cenario.saldo(nubank)).isEqualByComparingTo("1000.00");
        }

        @Test
        void contaDeDestinoDeOutroUsuarioE404ENadaEGravado() {
            cenario.entrarComo(cenario.bia);
            UUID contaDaBia = cenario.conta("Conta da Bia", "0.00");
            cenario.entrarComo(cenario.ana);

            assertThatThrownBy(() -> criar.executar(nubank, contaDaBia, BigDecimal.TEN, HOJE, null))
                    .isInstanceOf(RecursoNaoEncontradoException.class);
            assertThat(linhasDeTransferencia()).isZero();
        }

        @Test
        void contaArquivadaNaoRecebeTransferencia() {
            new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(inter);

            assertThatThrownBy(() -> criar.executar(nubank, inter, BigDecimal.TEN, HOJE, null))
                    .isInstanceOf(RegraDeNegocioException.class);
            assertThat(linhasDeTransferencia()).isZero();
        }
    }

    @Nested
    class Editar {

        @Test
        void mudaAsDuasLinhasEOSaldoDasDuasContas() {
            UUID id = criar.executar(nubank, inter, new BigDecimal("300.00"), HOJE, null)
                    .transferenciaId();

            TransferenciaDto editada =
                    editar.executar(id, new BigDecimal("120.00"), LocalDate.of(2026, 12, 12), "Aporte");

            assertThat(editada.saida().valor()).isEqualByComparingTo("-120.00");
            assertThat(cenario.saldo(nubank)).isEqualByComparingTo("880.00");
            assertThat(cenario.saldo(inter)).isEqualByComparingTo("120.00");
        }

        @Test
        void dataDeAmanhaERecusadaENadaMuda() {
            UUID id = criar.executar(nubank, inter, new BigDecimal("300.00"), HOJE, null)
                    .transferenciaId();

            assertThatThrownBy(() -> editar.executar(id, new BigDecimal("300.00"), AMANHA, null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
            assertThat(cenario.lancamentos.listarPorTransferencia(id, cenario.ana))
                    .allSatisfy(linha -> assertThat(linha.getData()).isEqualTo(HOJE));
        }

        @Test
        void transferenciaDeOutroUsuarioE404() {
            UUID id = criar.executar(nubank, inter, BigDecimal.TEN, HOJE, null).transferenciaId();
            cenario.entrarComo(cenario.bia);

            assertThatThrownBy(() -> editar.executar(id, BigDecimal.ONE, HOJE, null))
                    .isInstanceOf(RecursoNaoEncontradoException.class);
            cenario.entrarComo(cenario.ana);
            assertThat(cenario.saldo(inter)).isEqualByComparingTo("10.00");
        }
    }

    @Nested
    class Excluir {

        @Test
        void apagaAsDuasLinhasEDevolveOsSaldos() {
            UUID id = criar.executar(nubank, inter, new BigDecimal("300.00"), HOJE, null)
                    .transferenciaId();

            excluir.executar(id);

            assertThat(linhasDeTransferencia()).isZero();
            assertThat(cenario.saldo(nubank)).isEqualByComparingTo("1000.00");
            assertThat(cenario.saldo(inter)).isEqualByComparingTo("0.00");
        }

        @Test
        void transferenciaDeOutroUsuarioE404() {
            UUID id = criar.executar(nubank, inter, BigDecimal.TEN, HOJE, null).transferenciaId();
            cenario.entrarComo(cenario.bia);

            assertThatThrownBy(() -> excluir.executar(id)).isInstanceOf(RecursoNaoEncontradoException.class);
            assertThat(linhasDeTransferencia()).isEqualTo(2);
        }
    }
}
