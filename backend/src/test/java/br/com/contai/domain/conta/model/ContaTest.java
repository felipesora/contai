package br.com.contai.domain.conta.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContaTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();

    private Conta contaCom(String saldoInformado) {
        return Conta.criar(
                userId, "Nubank", TipoConta.CORRENTE, "Nubank", null, new BigDecimal(saldoInformado), DIA_14, clock);
    }

    /** Lançado no próprio dia: aqui importa só a data em relação à referência da conta. */
    private Lancamento lancamento(Conta conta, TipoLancamento tipo, String valor, LocalDate data, boolean incluido) {
        return Lancamento.criar(
                userId, conta.getId(), tipo, new BigDecimal(valor), data, null, null, incluido, data, clock);
    }

    /** Como o banco calcula o saldo: SALDO_INICIAL + soma dos outros lançamentos. */
    private BigDecimal saldoAtual(Conta conta, List<Lancamento> lancamentos) {
        BigDecimal saldo = conta.calcularSaldoInicial(lancamentos);
        for (Lancamento lancamento : lancamentos) {
            saldo = saldo.add(lancamento.getValor());
        }
        return saldo;
    }

    @Nested
    class Criar {

        @Test
        void guardaOSaldoInformadoEODiaEmQueFoiInformado() {
            Conta conta = contaCom("4100.00");

            assertThat(conta.getSaldoInformado()).isEqualByComparingTo("4100.00");
            assertThat(conta.getDataReferencia()).isEqualTo(DIA_14);
            assertThat(conta.isArquivada()).isFalse();
        }

        @Test
        void investimentoExigeProduto() {
            assertThatThrownBy(() -> Conta.criar(
                            userId, "Reserva", TipoConta.INVESTIMENTO, "XP", null, BigDecimal.TEN, DIA_14, clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void aceitaInvestimentoComProduto() {
            Conta conta =
                    Conta.criar(userId, "Reserva", TipoConta.INVESTIMENTO, "XP", "CDB", BigDecimal.TEN, DIA_14, clock);

            assertThat(conta.getProduto()).isEqualTo("CDB");
        }

        @Test
        void contaQueNaoEInvestimentoNaoTemProduto() {
            assertThatThrownBy(() -> Conta.criar(
                            userId, "Nubank", TipoConta.CORRENTE, "Nubank", "CDB", BigDecimal.TEN, DIA_14, clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaNomeEmBranco() {
            assertThatThrownBy(() ->
                            Conta.criar(userId, "  ", TipoConta.DINHEIRO, null, null, BigDecimal.TEN, DIA_14, clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaSaldoComMaisDeDuasCasas() {
            assertThatThrownBy(() -> contaCom("10.005")).isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class InclusaoNoSaldoInformado {

        private final Conta conta = contaCom("4100.00");

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void lancamentoAnteriorEstaIncluidoSemPerguntar(boolean resposta) {
            Lancamento l = lancamento(conta, TipoLancamento.RECEITA, "10.00", DIA_14.minusDays(1), resposta);

            assertThat(conta.incluiNoSaldoInformado(l)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void lancamentoDoMesmoDiaSegueARespostaDoUsuario(boolean resposta) {
            Lancamento l = lancamento(conta, TipoLancamento.RECEITA, "10.00", DIA_14, resposta);

            assertThat(conta.incluiNoSaldoInformado(l)).isEqualTo(resposta);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void lancamentoPosteriorNaoEstaIncluido(boolean resposta) {
            Lancamento l = lancamento(conta, TipoLancamento.RECEITA, "10.00", DIA_14.plusDays(1), resposta);

            assertThat(conta.incluiNoSaldoInformado(l)).isFalse();
        }
    }

    @Nested
    class CalcularSaldoInicial {

        @Test
        void semLancamentosEOProprioSaldoInformado() {
            assertThat(contaCom("4100.00").calcularSaldoInicial(List.of())).isEqualByComparingTo("4100.00");
        }

        @Test
        void exemploDoDocSalarioAnteriorLancadoDepoisNaoMudaOSaldoAtual() {
            Conta conta = contaCom("4100.00");
            List<Lancamento> lancamentos =
                    List.of(lancamento(conta, TipoLancamento.RECEITA, "4000.00", LocalDate.of(2026, 12, 5), false));

            assertThat(conta.calcularSaldoInicial(lancamentos)).isEqualByComparingTo("100.00");
            assertThat(saldoAtual(conta, lancamentos)).isEqualByComparingTo("4100.00");
        }

        @Test
        void lancamentoPosteriorMudaOSaldoAtual() {
            Conta conta = contaCom("4100.00");
            List<Lancamento> lancamentos =
                    List.of(lancamento(conta, TipoLancamento.DESPESA, "-50.00", DIA_14.plusDays(1), false));

            assertThat(conta.calcularSaldoInicial(lancamentos)).isEqualByComparingTo("4100.00");
            assertThat(saldoAtual(conta, lancamentos)).isEqualByComparingTo("4050.00");
        }

        @Test
        void naoSomaOProprioSaldoInicial() {
            Conta conta = contaCom("4100.00");
            Lancamento saldoInicial =
                    Lancamento.criarSaldoInicial(userId, conta.getId(), new BigDecimal("4100.00"), DIA_14, clock);

            assertThat(conta.calcularSaldoInicial(List.of(saldoInicial))).isEqualByComparingTo("4100.00");
        }

        @Test
        void recusaLancamentoDeOutraConta() {
            Conta conta = contaCom("100.00");
            Conta outra = contaCom("100.00");
            List<Lancamento> lancamentos = List.of(lancamento(outra, TipoLancamento.RECEITA, "10.00", DIA_14, false));

            assertThatThrownBy(() -> conta.calcularSaldoInicial(lancamentos))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class DataDoSaldoInicial {

        @Test
        void semLancamentoAnteriorFicaNaDataDeReferencia() {
            Conta conta = contaCom("4100.00");
            List<Lancamento> lancamentos =
                    List.of(lancamento(conta, TipoLancamento.DESPESA, "-50.00", DIA_14.plusDays(1), false));

            assertThat(conta.dataDoSaldoInicial(lancamentos)).isEqualTo(DIA_14);
        }

        @Test
        void ficaNoDiaDoLancamentoMaisAntigo() {
            Conta conta = contaCom("4100.00");
            List<Lancamento> lancamentos = List.of(
                    lancamento(conta, TipoLancamento.RECEITA, "4000.00", LocalDate.of(2026, 12, 5), false),
                    lancamento(conta, TipoLancamento.DESPESA, "-10.00", LocalDate.of(2026, 12, 1), false));

            assertThat(conta.dataDoSaldoInicial(lancamentos)).isEqualTo(LocalDate.of(2026, 12, 1));
        }
    }

    @Nested
    class Editar {

        @Test
        void trocaNomeInstituicaoEProduto() {
            Conta conta =
                    Conta.criar(userId, "Reserva", TipoConta.INVESTIMENTO, "XP", "CDB", BigDecimal.TEN, DIA_14, clock);

            conta.editar("Tesouro", "Rico", "Tesouro Selic");

            assertThat(conta.getNome()).isEqualTo("Tesouro");
            assertThat(conta.getInstituicao()).isEqualTo("Rico");
            assertThat(conta.getProduto()).isEqualTo("Tesouro Selic");
        }

        @Test
        void mantemARegraDoProduto() {
            Conta conta = contaCom("100.00");

            assertThatThrownBy(() -> conta.editar("Nubank", "Nubank", "CDB"))
                    .isInstanceOf(RegraDeNegocioException.class);
            assertThat(conta.getProduto()).isNull();
        }

        @Test
        void recusaContaArquivada() {
            Conta conta = contaCom("100.00");
            conta.arquivar();

            assertThatThrownBy(() -> conta.editar("Outro nome", null, null))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class CorrigirSaldoDeHoje {

        @Test
        void gravaOValorEMoveADataDeReferencia() {
            Conta conta = contaCom("4100.00");

            conta.corrigirSaldoDeHoje(new BigDecimal("4000.00"), DIA_14.plusDays(2));

            assertThat(conta.getSaldoInformado()).isEqualByComparingTo("4000.00");
            assertThat(conta.getDataReferencia()).isEqualTo(DIA_14.plusDays(2));
        }

        @Test
        void lancamentoQueEraPosteriorPassaAEstarNoSaldoInformado() {
            Conta conta = contaCom("4100.00");
            List<Lancamento> lancamentos =
                    List.of(lancamento(conta, TipoLancamento.DESPESA, "-50.00", DIA_14.plusDays(1), false));

            conta.corrigirSaldoDeHoje(new BigDecimal("4000.00"), DIA_14.plusDays(2));

            assertThat(conta.calcularSaldoInicial(lancamentos)).isEqualByComparingTo("4050.00");
            assertThat(saldoAtual(conta, lancamentos)).isEqualByComparingTo("4000.00");
        }

        @Test
        void recusaDataAnteriorAReferenciaAtual() {
            Conta conta = contaCom("4100.00");

            assertThatThrownBy(() -> conta.corrigirSaldoDeHoje(BigDecimal.TEN, DIA_14.minusDays(1)))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaContaArquivada() {
            Conta conta = contaCom("4100.00");
            conta.arquivar();

            assertThatThrownBy(() -> conta.corrigirSaldoDeHoje(BigDecimal.TEN, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class Arquivar {

        @Test
        void arquivaAConta() {
            Conta conta = contaCom("100.00");

            conta.arquivar();

            assertThat(conta.isArquivada()).isTrue();
        }

        @Test
        void recusaArquivarDuasVezes() {
            Conta conta = contaCom("100.00");
            conta.arquivar();

            assertThatThrownBy(conta::arquivar).isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void desarquivaAConta() {
            Conta conta = contaCom("100.00");
            conta.arquivar();

            conta.desarquivar();

            assertThat(conta.isArquivada()).isFalse();
        }

        @Test
        void recusaDesarquivarContaAtiva() {
            Conta conta = contaCom("100.00");

            assertThatThrownBy(conta::desarquivar)
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A conta já está ativa.");
        }
    }
}
