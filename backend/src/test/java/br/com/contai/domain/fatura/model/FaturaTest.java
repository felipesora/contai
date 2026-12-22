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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Cartão que fecha 5 e vence 10: a fatura de 12/2026 fecha em 07/12 e vence em 10/12. */
class FaturaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
    private final CicloDoCartao ciclo = CicloDoCartao.semAjustes(regras);
    private final Cartao cartao = CartaoDeTeste.com(regras);

    // ---------- itens e total ----------

    @Test
    void somaAParcelaDoMesDeCadaCompraEDescontaOEstorno() {
        Compra tenis = compra("-100.00", 3, DEZEMBRO);
        Compra mercado = compra("-80.00", 1, JANEIRO);
        Compra estorno = estorno("30.00", JANEIRO);
        Compra deFevereiro = compra("-999.00", 1, FEVEREIRO);

        Fatura fatura = calcular(JANEIRO, List.of(tenis, mercado, estorno, deFevereiro), HOJE);

        ItemDaFatura segundaDoTenis = new ItemDaFatura(tenis, 2);
        ItemDaFatura doMercado = new ItemDaFatura(mercado, 1);
        assertThat(fatura.itens()).containsExactly(segundaDoTenis, doMercado, new ItemDaFatura(estorno, 1));
        assertThat(fatura.total()).isEqualByComparingTo("-83.33");
        assertThat(fatura.mesReferencia()).isEqualTo(JANEIRO);
        assertThat(fatura.datas()).isEqualTo(ciclo.datasDe(JANEIRO));
    }

    @Test
    void faturaSemComprasTemTotalZeroComDuasCasas() {
        Fatura fatura = calcular(JANEIRO, List.of(), HOJE);

        assertThat(fatura.itens()).isEmpty();
        assertThat(fatura.total()).isEqualTo(new BigDecimal("0.00"));
    }

    // ---------- situação ----------

    @ParameterizedTest
    @CsvSource({"2026-12, ATRASADA", "2027-01, ABERTA", "2027-02, FUTURA"})
    void situacaoDeCadaFaturaEm14DeDezembro(YearMonth mes, SituacaoFatura situacao) {
        Fatura fatura = calcular(mes, List.of(compra("-300.00", 1, mes)), HOJE);

        assertThat(fatura.situacao()).isEqualTo(situacao);
    }

    @ParameterizedTest
    @CsvSource({
        "2026-11-04, FUTURA",
        "2026-11-05, ABERTA",
        "2026-12-06, ABERTA",
        "2026-12-07, FECHADA",
        "2026-12-10, FECHADA",
        "2026-12-11, ATRASADA"
    })
    void situacaoMudaNoDiaCerto(LocalDate hoje, SituacaoFatura situacao) {
        Fatura fatura = calcular(DEZEMBRO, List.of(compra("-300.00", 1, DEZEMBRO)), hoje);

        assertThat(fatura.situacao()).isEqualTo(situacao);
    }

    @Test
    void semCobrancaQuandoFechaZeradaOuComCredito() {
        Compra compra = compra("-300.00", 1, DEZEMBRO);

        Fatura vazia = calcular(DEZEMBRO, List.of(), HOJE);
        Fatura zerada = calcular(DEZEMBRO, List.of(compra, estorno("300.00", DEZEMBRO)), HOJE);
        Fatura comCredito = calcular(DEZEMBRO, List.of(compra, estorno("350.00", DEZEMBRO)), HOJE);

        assertThat(vazia.situacao()).isEqualTo(SituacaoFatura.SEM_COBRANCA);
        assertThat(zerada.situacao()).isEqualTo(SituacaoFatura.SEM_COBRANCA);
        assertThat(comCredito.situacao()).isEqualTo(SituacaoFatura.SEM_COBRANCA);
        assertThat(comCredito.total()).isEqualByComparingTo("50.00");
    }

    @Test
    void faturaAbertaSemComprasContinuaAberta() {
        assertThat(calcular(JANEIRO, List.of(), HOJE).situacao()).isEqualTo(SituacaoFatura.ABERTA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-07", "2026-12-14"})
    void pagamentoValeMaisQueAsDatas(LocalDate hoje) {
        List<Compra> compras = List.of(compra("-300.00", 1, DEZEMBRO));

        Fatura fatura = Fatura.calcular(ciclo, DEZEMBRO, compras, new BigDecimal("0.00"), true, null, hoje);

        assertThat(fatura.situacao()).isEqualTo(SituacaoFatura.PAGA);
    }

    // ---------- auxiliares ----------

    private Fatura calcular(YearMonth mes, List<Compra> compras, LocalDate hoje) {
        return Fatura.calcular(ciclo, mes, compras, new BigDecimal("0.00"), false, null, hoje);
    }

    private Compra compra(String valor, int parcelas, YearMonth primeiraFatura) {
        return CompraDeTeste.criar(cartao, TipoCompra.COMPRA, new BigDecimal(valor), parcelas, HOJE, primeiraFatura);
    }

    private Compra estorno(String valor, YearMonth fatura) {
        return CompraDeTeste.criar(cartao, TipoCompra.ESTORNO, new BigDecimal(valor), 1, HOJE, fatura);
    }
}
