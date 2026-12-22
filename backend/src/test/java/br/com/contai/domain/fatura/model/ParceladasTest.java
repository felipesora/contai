package br.com.contai.domain.fatura.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CartaoDeTeste;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.CompraDeTeste;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Quais parcelas ainda faltam pagar (issue #271). O cartão fecha 5 e vence 10: em 14/12/2026 a fatura aberta é a de
 * 01/2027, e a de 12/2026 fechou em 07/12.
 */
class ParceladasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
    private final Cartao cartao = CartaoDeTeste.com(regras);

    // ---------- o que falta pagar ----------

    @ParameterizedTest
    @CsvSource({"2026-12-07, FECHADA", "2026-12-14, ATRASADA"})
    void parcelaEmFaturaFechadaOuAtrasadaAindaFalta(LocalDate hoje, SituacaoFatura situacao) {
        List<Compra> compras = List.of(compra("-300.00", 3, DEZEMBRO));

        assertThat(faturas().calcular(DEZEMBRO, compras, hoje).situacao()).isEqualTo(situacao);
        ParceladaEmAndamento parcelada = unica(faturas().parceladas(compras, hoje));
        assertThat(parcelada.restantes()).hasSize(3);
        assertThat(parcelada.proximaFatura()).isEqualTo(DEZEMBRO);
    }

    @Test
    void parcelaPagaNaoFaltaEOsCentavosDaPrimeiraSaemJunto() {
        List<Compra> compras = List.of(compra("-100.00", 3, DEZEMBRO));

        assertThat(unica(faturas().parceladas(compras, HOJE)).valorRestante()).isEqualByComparingTo("-100.00");
        ParceladaEmAndamento depois = unica(faturas(DEZEMBRO).parceladas(compras, HOJE));
        assertThat(depois.valorRestante()).isEqualByComparingTo("-66.66");
        assertThat(depois.proximaFatura()).isEqualTo(JANEIRO);
        assertThat(depois.proxima().valor()).isEqualByComparingTo("-33.33");
    }

    @Test
    void comTodasPagasSaiDaLista() {
        List<Compra> compras = List.of(compra("-180.00", 2, NOVEMBRO));

        assertThat(faturas(NOVEMBRO, DEZEMBRO).parceladas(compras, HOJE)).isEmpty();
        assertThat(faturas(NOVEMBRO).parceladas(compras, HOJE)).hasSize(1);
    }

    @Test
    void faturaPagaForaDeOrdemDeixaAAnteriorFaltando() {
        List<Compra> compras = List.of(compra("-300.00", 3, NOVEMBRO));

        ParceladaEmAndamento parcelada = unica(faturas(DEZEMBRO).parceladas(compras, HOJE));

        assertThat(parcelada.proximaFatura()).isEqualTo(NOVEMBRO);
        assertThat(parcelada.restantes()).extracting(ItemDaFatura::parcela).containsExactly(1, 3);
    }

    @Test
    void parcelaDeFaturaQuitadaJuntoComUmaPagaNaoFalta() {
        List<Compra> compras =
                List.of(compra("-150.00", 3, NOVEMBRO), estorno("60.00", NOVEMBRO), compra("-100.00", 1, DEZEMBRO));

        assertThat(faturas(DEZEMBRO).quitadas(compras)).containsEntry(NOVEMBRO, DEZEMBRO);
        ParceladaEmAndamento parcelada = unica(faturas(DEZEMBRO).parceladas(compras, HOJE));
        assertThat(parcelada.proximaFatura()).isEqualTo(JANEIRO);
        assertThat(parcelada.restantes()).hasSize(1);
    }

    /** Sem isso, uma compra cancelada ficaria na lista até a pessoa pagar alguma fatura mais nova. */
    @Test
    void parcelaDeFaturaQueFechouSemCobrancaNaoFaltaMesmoSemNenhumaPaga() {
        List<Compra> compras = List.of(compra("-150.00", 3, NOVEMBRO), estorno("150.00", NOVEMBRO));

        ParceladaEmAndamento emDezembro = unica(faturas().parceladas(compras, HOJE));
        assertThat(emDezembro.restantes()).extracting(ItemDaFatura::parcela).containsExactly(3);
        LocalDate comTodasFechadas = LocalDate.of(2027, 1, 20);
        assertThat(faturas().parceladas(compras, comTodasFechadas)).isEmpty();
    }

    // ---------- quais compras entram ----------

    @Test
    void compraAVistaEEstornoNaoEntram() {
        List<Compra> compras = List.of(compra("-80.00", 1, JANEIRO), estorno("30.00", JANEIRO));

        assertThat(faturas().parceladas(compras, HOJE)).isEmpty();
        assertThat(faturas().parceladas(List.of(), HOJE)).isEmpty();
    }

    @Test
    void compraQueSoComecaNaProximaFaturaEntra() {
        ParceladaEmAndamento parcelada = unica(faturas().parceladas(List.of(compra("-400.00", 4, FEVEREIRO)), HOJE));

        assertThat(parcelada.proximaFatura()).isEqualTo(FEVEREIRO);
        assertThat(parcelada.restantes()).hasSize(4);
    }

    // ---------- auxiliares ----------

    private FaturasDoCartao faturas(YearMonth... pagas) {
        return new FaturasDoCartao(NOVEMBRO, CicloDoCartao.semAjustes(regras), Set.of(pagas));
    }

    private static ParceladaEmAndamento unica(List<ParceladaEmAndamento> parceladas) {
        assertThat(parceladas).hasSize(1);
        return parceladas.getFirst();
    }

    private Compra compra(String valor, int parcelas, YearMonth primeiraFatura) {
        return CompraDeTeste.criar(cartao, TipoCompra.COMPRA, new BigDecimal(valor), parcelas, HOJE, primeiraFatura);
    }

    private Compra estorno(String valor, YearMonth fatura) {
        return CompraDeTeste.criar(cartao, TipoCompra.ESTORNO, new BigDecimal(valor), 1, HOJE, fatura);
    }
}
