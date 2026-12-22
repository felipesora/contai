package br.com.contai.domain.lancamento.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class LancamentoTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();
    private final UUID contaId = UUID.randomUUID();

    private Lancamento criar(TipoLancamento tipo, String valor) {
        return Lancamento.criar(
                userId, contaId, tipo, new BigDecimal(valor), DIA_14, "Mercado", null, false, DIA_14, clock);
    }

    private Lancamento saldoInicial(String valor) {
        return Lancamento.criarSaldoInicial(userId, contaId, new BigDecimal(valor), DIA_14, clock);
    }

    @Nested
    class Criar {

        @ParameterizedTest
        @CsvSource({"RECEITA, 4000.00", "DESPESA, -120.35"})
        void aceitaValorComOSinalDoTipo(TipoLancamento tipo, String valor) {
            Lancamento l = criar(tipo, valor);

            assertThat(l.getTipo()).isEqualTo(tipo);
            assertThat(l.getValor()).isEqualByComparingTo(valor);
            assertThat(l.getTransferenciaId()).isNull();
        }

        @ParameterizedTest
        @CsvSource({"RECEITA, -10.00", "RECEITA, 0.00", "DESPESA, 10.00", "DESPESA, 0.00"})
        void recusaValorComSinalErradoOuZero(TipoLancamento tipo, String valor) {
            assertThatThrownBy(() -> criar(tipo, valor)).isInstanceOf(RegraDeNegocioException.class);
        }

        @ParameterizedTest
        @EnumSource(
                value = TipoLancamento.class,
                names = {"TRANSFERENCIA", "SALDO_INICIAL"})
        void naoCriaTransferenciaNemSaldoInicialDireto(TipoLancamento tipo) {
            assertThatThrownBy(() -> criar(tipo, "10.00")).isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaValorComMaisDeDuasCasas() {
            assertThatThrownBy(() -> criar(TipoLancamento.RECEITA, "10.005"))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaLancamentoSemData() {
            assertThatThrownBy(() -> Lancamento.criar(
                            userId,
                            contaId,
                            TipoLancamento.RECEITA,
                            BigDecimal.TEN,
                            null,
                            null,
                            null,
                            false,
                            DIA_14,
                            clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaDataDepoisDeHoje() {
            assertThatThrownBy(() -> Lancamento.criar(
                            userId,
                            contaId,
                            TipoLancamento.DESPESA,
                            new BigDecimal("-300.00"),
                            DIA_14.plusDays(1),
                            "Aluguel",
                            null,
                            false,
                            DIA_14,
                            clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
        }

        @Test
        void aceitaDataDeHojeEDoPassado() {
            assertThat(criar(TipoLancamento.RECEITA, "10.00").getData()).isEqualTo(DIA_14);
            assertThat(Lancamento.criar(
                                    userId,
                                    contaId,
                                    TipoLancamento.RECEITA,
                                    BigDecimal.TEN,
                                    DIA_14.minusYears(1),
                                    null,
                                    null,
                                    false,
                                    DIA_14,
                                    clock)
                            .getData())
                    .isEqualTo(DIA_14.minusYears(1));
        }
    }

    @Nested
    class Editar {

        @Test
        void atualizaValorDataDescricaoEResposta() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            l.editar(new BigDecimal("-25.50"), DIA_14.minusDays(1), "Feira", null, true, DIA_14);

            assertThat(l.getValor()).isEqualByComparingTo("-25.50");
            assertThat(l.getData()).isEqualTo(DIA_14.minusDays(1));
            assertThat(l.getDescricao()).isEqualTo("Feira");
            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void recusaSinalErrado() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            assertThatThrownBy(() -> l.editar(new BigDecimal("10.00"), DIA_14, null, null, false, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaDataDepoisDeHojeENaoMudaNada() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            assertThatThrownBy(() -> l.editar(new BigDecimal("-20.00"), DIA_14.plusDays(1), null, null, false, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
            assertThat(l.getData()).isEqualTo(DIA_14);
            assertThat(l.getValor()).isEqualByComparingTo("-10.00");
        }
    }

    @Nested
    class EntraNaCorrecaoDeHoje {

        @Test
        void lancamentoDeHojeAindaNaoIncluidoEntra() {
            assertThat(criar(TipoLancamento.DESPESA, "-50.00").entraNaCorrecaoDeHoje(DIA_14))
                    .isTrue();
        }

        @Test
        void lancamentoJaIncluidoNumaCorrecaoAnteriorNaoEntra() {
            Lancamento freela = criar(TipoLancamento.RECEITA, "500.00");
            freela.marcarComoIncluidoNoSaldoInicial();

            assertThat(freela.entraNaCorrecaoDeHoje(DIA_14)).isFalse();
        }

        @Test
        void lancamentoDeOutroDiaNaoEntra() {
            assertThat(criar(TipoLancamento.DESPESA, "-50.00").entraNaCorrecaoDeHoje(DIA_14.plusDays(1)))
                    .isFalse();
        }

        @Test
        void saldoInicialNaoEntra() {
            assertThat(saldoInicial("100.00").entraNaCorrecaoDeHoje(DIA_14)).isFalse();
        }
    }

    @Nested
    class MarcarComoIncluidoNoSaldoInicial {

        @Test
        void marcaReceitaOuDespesa() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            l.marcarComoIncluidoNoSaldoInicial();

            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void marcaSoALinhaDeTransferenciaDaConta() {
            Transferencia t = Transferencia.criar(
                    userId, contaId, UUID.randomUUID(), BigDecimal.TEN, DIA_14, null, false, false, DIA_14, clock);

            t.saida().marcarComoIncluidoNoSaldoInicial();

            assertThat(t.saida().isIncluidoNoSaldoInicial()).isTrue();
            assertThat(t.entrada().isIncluidoNoSaldoInicial()).isFalse();
        }

        @Test
        void naoMarcaOSaldoInicial() {
            Lancamento l = saldoInicial("100.00");

            assertThatThrownBy(l::marcarComoIncluidoNoSaldoInicial).isInstanceOf(IllegalStateException.class);
            assertThat(l.isIncluidoNoSaldoInicial()).isFalse();
        }
    }

    @Nested
    class SaldoInicial {

        @ParameterizedTest
        @ValueSource(strings = {"100.00", "0.00", "-350.00"})
        void aceitaQualquerSinal(String valor) {
            Lancamento l = saldoInicial(valor);

            assertThat(l.getTipo()).isEqualTo(TipoLancamento.SALDO_INICIAL);
            assertThat(l.getValor()).isEqualByComparingTo(valor);
        }

        @Test
        void naoEEditadoPeloUsuario() {
            Lancamento l = saldoInicial("100.00");

            assertThatThrownBy(() -> l.editar(BigDecimal.ONE, DIA_14, null, null, false, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recalcularTrocaOValorEAData() {
            Lancamento l = saldoInicial("4100.00");

            l.recalcularSaldoInicial(new BigDecimal("100.00"), LocalDate.of(2026, 12, 5));

            assertThat(l.getValor()).isEqualByComparingTo("100.00");
            assertThat(l.getData()).isEqualTo(LocalDate.of(2026, 12, 5));
        }

        @Test
        void soOSaldoInicialERecalculado() {
            Lancamento l = criar(TipoLancamento.RECEITA, "10.00");

            assertThatThrownBy(() -> l.recalcularSaldoInicial(BigDecimal.ONE, DIA_14))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    /** Tabela de validação da categoria (ADR 0024, issue #126); o 404 fica no caso de uso. */
    @Nested
    class CategoriaDoLancamento {

        private final Categoria mercado = Categoria.criar(userId, "Mercado", TipoCategoria.DESPESA, clock);
        private final Categoria salario = Categoria.criar(userId, "Salário", TipoCategoria.RECEITA, clock);

        private Lancamento despesa(Categoria categoria) {
            return Lancamento.criar(
                    userId,
                    contaId,
                    TipoLancamento.DESPESA,
                    new BigDecimal("-50.00"),
                    DIA_14,
                    null,
                    categoria,
                    false,
                    DIA_14,
                    clock);
        }

        private Categoria arquivada(String nome) {
            Categoria categoria = Categoria.criar(userId, nome, TipoCategoria.DESPESA, clock);
            categoria.arquivar();
            return categoria;
        }

        private void editar(Lancamento lancamento, Categoria categoria) {
            lancamento.editar(new BigDecimal("-60.00"), DIA_14, null, categoria, false, DIA_14);
        }

        @Test
        void criarSemCategoriaFicaSemCategoria() {
            assertThat(despesa(null).getCategoriaId()).isNull();
        }

        @Test
        void criarComCategoriaDoMesmoTipoGuardaOId() {
            assertThat(despesa(mercado).getCategoriaId()).isEqualTo(mercado.getId());
        }

        @Test
        void criarComCategoriaDeOutroTipoE422() {
            assertThatThrownBy(() -> despesa(salario))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Salário é de receita, e este lançamento é uma despesa.");
        }

        @Test
        void criarReceitaComCategoriaDeDespesaE422() {
            assertThatThrownBy(() -> Lancamento.criar(
                            userId,
                            contaId,
                            TipoLancamento.RECEITA,
                            BigDecimal.TEN,
                            DIA_14,
                            null,
                            mercado,
                            false,
                            DIA_14,
                            clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Mercado é de despesa, e este lançamento é uma receita.");
        }

        @Test
        void criarComCategoriaArquivadaE422() {
            Categoria antiga = arquivada("Antiga");

            assertThatThrownBy(() -> despesa(antiga))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
        }

        @Test
        void editarTrocaACategoria() {
            Lancamento lancamento = despesa(mercado);
            Categoria lazer = Categoria.criar(userId, "Lazer", TipoCategoria.DESPESA, clock);

            editar(lancamento, lazer);

            assertThat(lancamento.getCategoriaId()).isEqualTo(lazer.getId());
        }

        @Test
        void editarSemCategoriaTiraACategoria() {
            Lancamento lancamento = despesa(mercado);

            editar(lancamento, null);

            assertThat(lancamento.getCategoriaId()).isNull();
        }

        @Test
        void editarComCategoriaDeOutroTipoE422ENaoMudaNada() {
            Lancamento lancamento = despesa(mercado);

            assertThatThrownBy(() -> editar(lancamento, salario)).isInstanceOf(RegraDeNegocioException.class);

            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
            assertThat(lancamento.getValor()).isEqualByComparingTo("-50.00");
        }

        @Test
        void editarMantendoACategoriaQueFoiArquivadaFunciona() {
            Lancamento lancamento = despesa(mercado);
            mercado.arquivar();

            editar(lancamento, mercado);

            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
            assertThat(lancamento.getValor()).isEqualByComparingTo("-60.00");
        }

        @Test
        void editarTrocandoParaOutraCategoriaArquivadaE422() {
            Lancamento lancamento = despesa(mercado);
            Categoria antiga = arquivada("Antiga");

            assertThatThrownBy(() -> editar(lancamento, antiga))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
        }

        @Test
        void saldoInicialETransferenciaNuncaTemCategoria() {
            Transferencia transferencia = Transferencia.criar(
                    userId,
                    contaId,
                    UUID.randomUUID(),
                    new BigDecimal("10.00"),
                    DIA_14,
                    null,
                    false,
                    false,
                    DIA_14,
                    clock);

            assertThat(saldoInicial("100.00").getCategoriaId()).isNull();
            assertThat(transferencia.saida().getCategoriaId()).isNull();
            assertThat(transferencia.entrada().getCategoriaId()).isNull();
        }
    }

    /** Troca só da categoria (issue #136): as mesmas regras de criar e editar, sem mexer no resto. */
    @Nested
    class TrocarCategoria {

        private final Categoria mercado = Categoria.criar(userId, "Mercado", TipoCategoria.DESPESA, clock);
        private final Categoria lazer = Categoria.criar(userId, "Lazer", TipoCategoria.DESPESA, clock);
        private final Categoria salario = Categoria.criar(userId, "Salário", TipoCategoria.RECEITA, clock);

        private Lancamento despesaCom(Categoria categoria) {
            return Lancamento.criar(
                    userId,
                    contaId,
                    TipoLancamento.DESPESA,
                    new BigDecimal("-50.00"),
                    DIA_14,
                    "Feira",
                    categoria,
                    true,
                    DIA_14,
                    clock);
        }

        private Lancamento linhaDeTransferencia() {
            return Transferencia.criar(
                            userId,
                            contaId,
                            UUID.randomUUID(),
                            new BigDecimal("30.00"),
                            DIA_14,
                            null,
                            false,
                            false,
                            DIA_14,
                            clock)
                    .saida();
        }

        private void naoMudouOResto(Lancamento lancamento) {
            assertThat(lancamento.getValor()).isEqualByComparingTo("-50.00");
            assertThat(lancamento.getData()).isEqualTo(DIA_14);
            assertThat(lancamento.getDescricao()).isEqualTo("Feira");
            assertThat(lancamento.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void trocaACategoriaENaoMudaOResto() {
            Lancamento lancamento = despesaCom(mercado);

            lancamento.trocarCategoria(lazer);

            assertThat(lancamento.getCategoriaId()).isEqualTo(lazer.getId());
            naoMudouOResto(lancamento);
        }

        @Test
        void categoriaNulaTiraACategoriaENaoMudaOResto() {
            Lancamento lancamento = despesaCom(mercado);

            lancamento.trocarCategoria(null);

            assertThat(lancamento.getCategoriaId()).isNull();
            naoMudouOResto(lancamento);
        }

        @Test
        void receitaRecebeCategoriaDeReceita() {
            Lancamento receita = criar(TipoLancamento.RECEITA, "4000.00");

            receita.trocarCategoria(salario);

            assertThat(receita.getCategoriaId()).isEqualTo(salario.getId());
        }

        @Test
        void categoriaDeOutroTipoE422ENaoMuda() {
            Lancamento lancamento = despesaCom(mercado);

            assertThatThrownBy(() -> lancamento.trocarCategoria(salario))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Salário é de receita, e este lançamento é uma despesa.");

            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
        }

        @Test
        void categoriaArquivadaQueOLancamentoNaoUsaE422ENaoMuda() {
            Lancamento lancamento = despesaCom(mercado);
            lazer.arquivar();

            assertThatThrownBy(() -> lancamento.trocarCategoria(lazer))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria Lazer está arquivada. Desarquive-a para usar de novo.");

            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
        }

        @Test
        void categoriaArquivadaQueOLancamentoJaUsaEMantida() {
            Lancamento lancamento = despesaCom(mercado);
            mercado.arquivar();

            lancamento.trocarCategoria(mercado);

            assertThat(lancamento.getCategoriaId()).isEqualTo(mercado.getId());
        }

        @Test
        void transferenciaE422ComCategoriaESemCategoria() {
            Lancamento linha = linhaDeTransferencia();

            assertThatThrownBy(() -> linha.trocarCategoria(mercado))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Transferência e saldo inicial não têm categoria.");
            assertThatThrownBy(() -> linha.trocarCategoria(null))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Transferência e saldo inicial não têm categoria.");
        }

        @Test
        void saldoInicialE422ComCategoriaESemCategoria() {
            Lancamento saldo = saldoInicial("100.00");

            assertThatThrownBy(() -> saldo.trocarCategoria(mercado)).isInstanceOf(RegraDeNegocioException.class);
            assertThatThrownBy(() -> saldo.trocarCategoria(null)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(saldo.getCategoriaId()).isNull();
        }
    }

    /** Confirmação de previsto (issue #154): as regras do criar, com a categoria da recorrência. */
    @Nested
    class PelaRecorrencia {

        private Lancamento salario(Categoria categoria, String valor, LocalDate data) {
            return Lancamento.criarPelaRecorrencia(
                    userId,
                    contaId,
                    TipoLancamento.RECEITA,
                    new BigDecimal(valor),
                    data,
                    "Salário",
                    categoria,
                    true,
                    DIA_14,
                    clock);
        }

        @Test
        void criaComACategoriaDaRecorrencia() {
            Categoria salario = Categoria.criar(userId, "Salário", TipoCategoria.RECEITA, clock);

            Lancamento l = salario(salario, "4000.00", DIA_14);

            assertThat(l.getTipo()).isEqualTo(TipoLancamento.RECEITA);
            assertThat(l.getDescricao()).isEqualTo("Salário");
            assertThat(l.getCategoriaId()).isEqualTo(salario.getId());
            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void aceitaACategoriaArquivadaDepoisDoCadastro() {
            Categoria salario = Categoria.criar(userId, "Salário", TipoCategoria.RECEITA, clock);
            salario.arquivar();

            assertThat(salario(salario, "4000.00", DIA_14).getCategoriaId()).isEqualTo(salario.getId());
        }

        @Test
        void semCategoriaFicaSemCategoria() {
            assertThat(salario(null, "4000.00", DIA_14).getCategoriaId()).isNull();
        }

        @Test
        void recusaDataFutura() {
            assertThatThrownBy(() -> salario(null, "4000.00", DIA_14.plusDays(1)))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaValorComSinalErrado() {
            assertThatThrownBy(() -> salario(null, "-4000.00", DIA_14)).isInstanceOf(RegraDeNegocioException.class);
        }
    }
}
