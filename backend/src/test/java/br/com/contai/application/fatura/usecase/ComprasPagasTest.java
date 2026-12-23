package br.com.contai.application.fatura.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.cartao.usecase.TrocarCategoriaDaCompraUseCase;
import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.categoria.usecase.TotaisDoMesUseCase;
import br.com.contai.application.fatura.dto.CompraPagaDto;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * As compras do cartão nos totais por categoria. Hoje é 14/12/2026, e o cartão fecha 10 e vence 17: as faturas de
 * 10/2026 a 12/2026 já fecharam. A conta foi informada em 01/10, com 5.000.
 */
class ComprasPagasTest {

    private static final LocalDate DIA_20_DE_OUTUBRO = LocalDate.of(2026, 10, 20);
    private static final YearMonth OUTUBRO = YearMonth.of(2026, 10);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "5000.00", LocalDate.of(2026, 10, 1));
    private final UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
    private final UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
    private final Cartao cartao = guardarCartao("Nubank");

    private final TotaisDoMesUseCase totais = new TotaisDoMesUseCase(
            cenario.lancamentos, cenario.categorias, cenario.comprasPagas, cenario.usuarioLogado);
    private final ListarComprasPagasUseCase listar = new ListarComprasPagasUseCase(
            cenario.comprasPagas, cenario.cartoes, cenario.contas, cenario.categorias, cenario.usuarioLogado);
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final PagarFaturaUseCase pagar = new PagarFaturaUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.contasDoUsuario,
            cenario.compras,
            cenario.faturas,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    @Test
    void compraContaNoMesDoPagamentoENaoNoDaCompraNemNoDaFatura() {
        compra(cartao, "-120.00", 1, NOVEMBRO, mercado);
        assertThat(totais.executar(DEZEMBRO)).isEmpty();

        pagar(cartao, NOVEMBRO, "-120.00");

        assertThat(totais.executar(OUTUBRO)).isEmpty();
        assertThat(totais.executar(NOVEMBRO)).isEmpty();
        assertThat(total(DEZEMBRO, mercado)).isEqualByComparingTo("-120.00");
    }

    @Test
    void parceladaContaSoAParcelaDaFaturaPaga() {
        compra(cartao, "-100.00", 3, NOVEMBRO, mercado);

        pagar(cartao, NOVEMBRO, "-33.34");
        assertThat(total(DEZEMBRO, mercado)).isEqualByComparingTo("-33.34");

        pagar(cartao, DEZEMBRO, "-33.33");
        assertThat(total(DEZEMBRO, mercado)).isEqualByComparingTo("-66.67");
    }

    @Test
    void estornoDiminuiOGastoEPodeDeixarACategoriaPositiva() {
        compra(cartao, "-100.00", 1, DEZEMBRO, lazer);
        compra(cartao, "-30.00", 1, DEZEMBRO, mercado);
        compra(cartao, "50.00", 1, DEZEMBRO, mercado);

        pagar(cartao, DEZEMBRO, "-80.00");

        assertThat(total(DEZEMBRO, mercado)).isEqualByComparingTo("20.00");
        assertThat(total(DEZEMBRO, lazer)).isEqualByComparingTo("-100.00");
    }

    @Test
    void semCategoriaJuntaLancamentosEComprasMasNaoOPagamento() {
        compra(cartao, "-40.00", 1, DEZEMBRO, null);
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-10.00"), HOJE, null, null, false);

        pagar(cartao, DEZEMBRO, "-40.00");

        assertThat(totais.executar(DEZEMBRO)).hasSize(1);
        assertThat(total(DEZEMBRO, null)).isEqualByComparingTo("-50.00");
    }

    @Test
    void somaDasDespesasFechaComOQueSaiuDasContas() {
        Cartao inter = guardarCartao("Inter");
        UUID reserva = cenario.contaDeInvestimento("Reserva", "0.00");
        compra(cartao, "-100.00", 3, NOVEMBRO, mercado);
        compra(cartao, "-59.90", 1, NOVEMBRO, null);
        compra(cartao, "15.00", 1, NOVEMBRO, lazer);
        compra(inter, "-200.01", 2, DEZEMBRO, lazer);
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-33.33"), HOJE, null, mercado, false);
        lancar.executar(conta, TipoLancamento.RECEITA, new BigDecimal("900.00"), HOJE, null, null, false);
        new CriarTransferenciaUseCase(
                        cenario.contasDoUsuario,
                        cenario.lancamentos,
                        cenario.recalculador,
                        cenario.calendario,
                        cenario.clock)
                .executar(conta, reserva, new BigDecimal("500.00"), HOJE, null, false, false);
        pagar(cartao, NOVEMBRO, "-78.24");
        pagar(inter, DEZEMBRO, "-100.01");

        BigDecimal porCategoria = BigDecimal.ZERO;
        for (TotalDoMesDto total : totais.executar(DEZEMBRO)) {
            if (total.tipo() == TipoCategoria.DESPESA) {
                porCategoria = porCategoria.add(total.total());
            }
        }
        BigDecimal saiuDasContas = BigDecimal.ZERO;
        for (Lancamento l : cenario.lancamentos.todos()) {
            if (l.getTipo() == TipoLancamento.DESPESA || l.getTipo() == TipoLancamento.PAGAMENTO_FATURA) {
                saiuDasContas = saiuDasContas.add(l.getValor());
            }
        }

        assertThat(porCategoria).isEqualTo(saiuDasContas);
        assertThat(porCategoria).isEqualByComparingTo("-211.58");
    }

    @Test
    void trocarACategoriaDeUmaCompraPagaMudaOsTotais() {
        UUID compra = compra(cartao, "-40.00", 1, DEZEMBRO, mercado);
        pagar(cartao, DEZEMBRO, "-40.00");

        TrocarCategoriaDaCompraUseCase trocar = new TrocarCategoriaDaCompraUseCase(
                cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.categoriasDoUsuario, cenario.compras);
        trocar.executar(compra, lazer);

        assertThat(totais.executar(DEZEMBRO)).hasSize(1);
        assertThat(total(DEZEMBRO, lazer)).isEqualByComparingTo("-40.00");
    }

    @Test
    void listaTrazCartaoContaECategoriaMesmoArquivados() {
        compra(cartao, "-100.00", 3, NOVEMBRO, mercado);
        pagar(cartao, NOVEMBRO, "-33.34");
        Cartao arquivado = cenario.cartoes.guardado(cartao.getId()).orElseThrow();
        arquivado.arquivar();
        cenario.cartoes.salvar(arquivado);

        List<CompraPagaDto> pagas = listar.executar(DEZEMBRO);

        assertThat(pagas).hasSize(1);
        CompraPagaDto paga = pagas.getFirst();
        assertThat(paga.cartao()).isEqualTo(new CompraPagaDto.Cartao(cartao.getId(), "Nubank"));
        assertThat(paga.mesFatura()).isEqualTo(NOVEMBRO);
        assertThat(paga.data()).isEqualTo(DIA_20_DE_OUTUBRO);
        assertThat(paga.dataPagamento()).isEqualTo(HOJE);
        assertThat(paga.parcela()).isEqualTo(1);
        assertThat(paga.parcelas()).isEqualTo(3);
        assertThat(paga.valor()).isEqualByComparingTo("-33.34");
        assertThat(paga.conta()).isEqualTo(new CompraPagaDto.Conta(conta, "Nubank conta", false));
        assertThat(paga.categoria()).isEqualTo(new CompraPagaDto.Categoria(mercado, "Mercado"));
        assertThat(total(DEZEMBRO, mercado)).isEqualByComparingTo("-33.34");
    }

    @Test
    void nadaDeOutroUsuarioAparece() {
        compra(cartao, "-40.00", 1, DEZEMBRO, mercado);
        pagar(cartao, DEZEMBRO, "-40.00");

        cenario.entrarComo(cenario.bia);

        assertThat(totais.executar(DEZEMBRO)).isEmpty();
        assertThat(listar.executar(DEZEMBRO)).isEmpty();
    }

    // ---------- auxiliares ----------

    private Cartao guardarCartao(String nome) {
        UUID id = UUID.randomUUID();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(10), RegraDeData.diaFixo(17));
        Instant agora = CenarioContas.AGORA;
        Cartao novo = Cartao.reconstituir(id, cenario.ana, nome, conta, null, regras, OUTUBRO, false, agora);
        cenario.cartoes.salvar(novo);
        return novo;
    }

    /** Feita em 20/10; valor positivo é estorno. */
    private UUID compra(Cartao doCartao, String valor, int parcelas, YearMonth fatura, UUID categoriaId) {
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        Compra compra = Compra.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                doCartao.getId(),
                tipo,
                reais,
                parcelas,
                0,
                DIA_20_DE_OUTUBRO,
                null,
                categoriaId,
                fatura,
                true,
                CenarioContas.AGORA);
        cenario.compras.salvar(compra);
        return compra.getId();
    }

    private void pagar(Cartao doCartao, YearMonth mes, String total) {
        pagar.executar(doCartao.getId(), mes, HOJE, conta, new BigDecimal(total), false);
    }

    private BigDecimal total(YearMonth mes, UUID categoriaId) {
        for (TotalDoMesDto total : totais.executar(mes)) {
            UUID id = total.categoria() == null ? null : total.categoria().id();
            if (total.tipo() == TipoCategoria.DESPESA && Objects.equals(id, categoriaId)) {
                return total.total();
            }
        }
        throw new AssertionError("Sem total da categoria " + categoriaId + " em " + mes);
    }
}
