package br.com.contai.domain.painel.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.painel.model.ContaDaCompra.Etapa;
import br.com.contai.domain.painel.model.FormaNoCartao.Parcela;
import br.com.contai.domain.painel.model.Movimento.Tipo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * O exemplo da issue #335. Hoje é 30/12/2026, com 10 dias de uso: saldo de 800, salário de 4.000 em 08/01 e em 05/02,
 * contas de 1.200 em 10/01 e fatura de 900 em 11/01. A compra é de 400, e a primeira parcela vence em 11/01.
 */
class ContaDaCompraTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 30);
    private static final BigDecimal COMPRA = new BigDecimal("400.00");
    private static final List<Movimento> MOVIMENTOS = List.of(
            new Movimento(LocalDate.of(2027, 1, 8), new BigDecimal("4000.00"), Tipo.RECEITA),
            new Movimento(LocalDate.of(2027, 1, 10), new BigDecimal("-1200.00"), Tipo.DESPESA),
            new Movimento(LocalDate.of(2027, 1, 11), new BigDecimal("-900.00"), Tipo.FATURA),
            new Movimento(LocalDate.of(2027, 2, 5), new BigDecimal("4000.00"), Tipo.RECEITA));

    private static final LocalDate VESPERA_DE_JANEIRO = LocalDate.of(2027, 1, 7);
    private static final LocalDate VESPERA_DE_FEVEREIRO = LocalDate.of(2027, 2, 4);

    @ParameterizedTest
    @CsvSource({
        "0, 400.00, 2300.00, 0, 0.00,   50.00, 2027-01-07",
        "1, 800.00, 2300.00, 0, 0.00,   63.88, 2027-02-04",
        "2, 800.00, 2500.00, 1, 200.00, 69.44, 2027-02-04"
    })
    void asOpcoesParamNasMesmasDuasDatas(
            int parcelas,
            BigDecimal emJaneiro,
            BigDecimal emFevereiro,
            int aPagar,
            BigDecimal falta,
            BigDecimal porDia,
            LocalDate sobraAte) {
        OpcaoDePagamento opcao = opcoes().get(parcelas);

        assertThat(opcao.conta().etapas())
                .extracting(Etapa::ate)
                .containsExactly(VESPERA_DE_JANEIRO, VESPERA_DE_FEVEREIRO);
        assertThat(opcao.conta().etapas()).extracting(Etapa::sobra).containsExactly(emJaneiro, emFevereiro);
        assertThat(opcao.conta().etapas()).allMatch(Etapa::vesperaDeReceber);
        assertThat(opcao.conta().parcelasAPagar()).isEqualTo(aPagar);
        assertThat(opcao.conta().faltaPagar()).isEqualTo(falta);
        assertThat(opcao.sobraPorDia().valor().setScale(2, RoundingMode.DOWN)).isEqualTo(porDia);
        assertThat(opcao.sobraPorDia().ate()).isEqualTo(sobraAte);
    }

    @Test
    void aSegundaEtapaSoTemOQueAconteceDepoisDaPrimeira() {
        BigDecimal zero = new BigDecimal("0.00");
        assertThat(opcoes().get(2).conta())
                .isEqualTo(new ContaDaCompra(
                        List.of(
                                new Etapa(
                                        VESPERA_DE_JANEIRO,
                                        true,
                                        zero,
                                        zero,
                                        zero,
                                        zero,
                                        0,
                                        null,
                                        new BigDecimal("800.00")),
                                new Etapa(
                                        VESPERA_DE_FEVEREIRO,
                                        true,
                                        new BigDecimal("4000.00"),
                                        new BigDecimal("1200.00"),
                                        new BigDecimal("900.00"),
                                        new BigDecimal("200.00"),
                                        1,
                                        null,
                                        new BigDecimal("2500.00"))),
                        LocalDate.of(2027, 1, 11),
                        1,
                        new BigDecimal("200.00")));
    }

    @Test
    void aVistaSaiTudoNaPrimeiraEtapaENaoTemParcelas() {
        ContaDaCompra conta = opcoes().getFirst().conta();

        assertThat(conta.etapas())
                .extracting(Etapa::compra)
                .containsExactly(new BigDecimal("400.00"), new BigDecimal("0.00"));
        assertThat(conta.etapas()).allMatch(e -> e.parcelasPagas() == null);
        assertThat(conta.vencimentoDaPrimeiraParcela()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
        "2027-01-10, 0, 0.00,   2, 400.00",
        "2027-01-11, 1, 200.00, 1, 200.00",
        "2027-02-10, 1, 200.00, 1, 200.00",
        "2027-02-11, 2, 400.00, 0, 0.00"
    })
    void contaSoAsParcelasQueVencemAteAData(
            LocalDate ate, int pagas, BigDecimal compra, int aPagar, BigDecimal falta) {
        ContaDaCompra conta = ContaDaCompra.calcular(pedido(), em(2), datas(ate), null);

        assertThat(conta.etapas().getFirst().parcelasPagas()).isEqualTo(pagas);
        assertThat(conta.etapas().getFirst().compra()).isEqualTo(compra);
        assertThat(conta.parcelasAPagar()).isEqualTo(aPagar);
        assertThat(conta.faltaPagar()).isEqualTo(falta);
        assertThat(conta.vencimentoDaPrimeiraParcela()).isEqualTo("2027-01-11");
    }

    @Test
    void soEVesperaDeReceberComReceitaNoDiaSeguinte() {
        // Em 10/01 vence uma despesa, e não uma receita
        assertThat(ContaDaCompra.calcular(pedido(), null, datas(VESPERA_DE_JANEIRO, LocalDate.of(2027, 1, 9)), null)
                        .etapas())
                .extracting(Etapa::vesperaDeReceber)
                .containsExactly(true, false);
    }

    private static SortedSet<LocalDate> datas(LocalDate... datas) {
        return new TreeSet<>(List.of(datas));
    }

    private static List<OpcaoDePagamento> opcoes() {
        return AvaliadorDeCompra.avaliar(pedido()).opcoes();
    }

    private static PedidoDeCompra pedido() {
        return new PedidoDeCompra(
                HOJE,
                COMPRA,
                COMPRA,
                new BigDecimal("800.00"),
                new BigDecimal("4000.00"),
                10,
                null,
                MOVIMENTOS,
                false,
                List.of(em(1), em(2)),
                Map.of(),
                null,
                new BigDecimal("0.1365"));
    }

    private static FormaNoCartao em(int vezes) {
        BigDecimal valor = COMPRA.divide(BigDecimal.valueOf(vezes));
        List<Parcela> parcelas = new ArrayList<>();
        List<Movimento> movimentos = new ArrayList<>(MOVIMENTOS);
        for (int i = 0; i < vezes; i++) {
            YearMonth fatura = YearMonth.of(2027, 1).plusMonths(i);
            parcelas.add(new Parcela(fatura, fatura.atDay(11), valor));
            movimentos.add(new Movimento(fatura.atDay(11), valor.negate(), Tipo.FATURA));
        }
        return new FormaNoCartao(parcelas, movimentos);
    }
}
