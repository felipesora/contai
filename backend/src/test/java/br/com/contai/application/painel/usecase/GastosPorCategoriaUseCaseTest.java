package br.com.contai.application.painel.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.categoria.usecase.TotaisDoMesUseCase;
import br.com.contai.application.fatura.usecase.PagarFaturaUseCase;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.painel.dto.GastoDaCategoriaDto;
import br.com.contai.application.painel.dto.MesDto;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoNoCartaoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

/**
 * Hoje é 14/12/2026, como no SaldosDoPainelUseCaseTest. O cartão Nubank fecha 10 e vence 17: a fatura de 12/2026
 * fechou em 10/12 e vence em 17/12; a aberta é a de 01/2027, que vence em 17/01.
 */
class GastosPorCategoriaUseCaseTest {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = MES_ATUAL;
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID nubank = cenario.conta("Nubank", "3000.00", LocalDate.of(2026, 11, 1));
    private final UUID cartao = guardarCartao("Nubank", 10, 17, DEZEMBRO);
    private final UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);

    private final TotaisDoMesUseCase totais = new TotaisDoMesUseCase(
            cenario.lancamentos, cenario.categorias, cenario.comprasPagas, cenario.usuarioLogado);
    private final GastosPorCategoriaUseCase gastos = new GastosPorCategoriaUseCase(
            totais,
            new CompromissosPendentes(
                    cenario.recorrencias,
                    cenario.ocorrencias,
                    cenario.cartoes,
                    cenario.compras,
                    cenario.faturas,
                    cenario.usuarioLogado),
            cenario.categorias,
            cenario.usuarioLogado,
            cenario.calendario);
    private final MesesDoPainelUseCase meses =
            new MesesDoPainelUseCase(cenario.lancamentos, cenario.usuarioLogado, cenario.calendario);
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final ConfirmarPrevistoNoCartaoUseCase confirmarNoCartao = new ConfirmarPrevistoNoCartaoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.ocorrencias,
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

    // ---------- pago e previsto ----------

    @Test
    void mercadoComLancamentoCompraPagaCompraNaoPagaERecorrencia() {
        // Fecha 20 e vence 27: a fatura de dezembro ainda está aberta
        UUID outro = guardarCartao("Inter", 20, 27, DEZEMBRO);
        despesa("-100.00", mercado);
        compra(cartao, "-200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO, mercado);
        pagar.executar(cartao, DEZEMBRO, HOJE, nubank, new BigDecimal("-200.00"), false);
        compra(outro, "-50.00", 1, HOJE, DEZEMBRO, mercado);
        naConta("Feira", "-80.00", 20, DEZEMBRO, mercado);

        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Mercado", "300.00", "130.00"));
    }

    @Test
    void parcelaDoisDeTresNoMesDoVencimento() {
        compra(cartao, "-300.00", 3, HOJE, JANEIRO, mercado);

        assertThat(linhas(DEZEMBRO)).isEmpty();
        assertThat(linhas(JANEIRO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
        assertThat(linhas(FEVEREIRO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
        assertThat(linhas(MARCO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
        assertThat(linhas(MARCO.plusMonths(1))).isEmpty();
    }

    @Test
    void netflixAntesDeConfirmarDepoisDeConfirmarEDepoisDePagarContaUmaVez() {
        UUID streaming = cenario.categoria("Streaming", TipoCategoria.DESPESA);
        // Dia 5 cai na fatura de dezembro, que vence em 17/12
        UUID netflix = noCartao("Netflix", "-40.00", 5, DEZEMBRO, streaming);

        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Streaming", "0.00", "40.00"));

        confirmarNoCartao.executar(netflix, DEZEMBRO, new BigDecimal("-40.00"), LocalDate.of(2026, 12, 5), cartao);

        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Streaming", "0.00", "40.00"));

        pagar.executar(cartao, DEZEMBRO, HOJE, nubank, new BigDecimal("-40.00"), false);

        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Streaming", "40.00", "0.00"));
        // A de janeiro continua prevista, na fatura de janeiro
        assertThat(linhas(JANEIRO)).containsExactly(tuple("Streaming", "0.00", "40.00"));
    }

    @Test
    void faturaPagaNoMesSeguinteAoVencimentoSaiDoPrevistoDeUmEEntraNoPagoDoOutro() {
        UUID antigo = guardarCartao("Antigo", 10, 17, NOVEMBRO);
        compra(antigo, "-60.00", 1, LocalDate.of(2026, 11, 1), NOVEMBRO, mercado);

        // Venceu em 17/11 e está atrasada: fica em novembro, e não em dezembro
        assertThat(linhas(NOVEMBRO)).containsExactly(tuple("Mercado", "0.00", "60.00"));
        assertThat(linhas(DEZEMBRO)).isEmpty();

        pagar.executar(antigo, NOVEMBRO, HOJE, nubank, new BigDecimal("-60.00"), false);

        assertThat(linhas(NOVEMBRO)).isEmpty();
        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Mercado", "60.00", "0.00"));
    }

    @Test
    void estornoMaiorQueAsComprasDeixaACategoriaNegativaEPorUltimo() {
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        compra(cartao, "-50.00", 1, HOJE, JANEIRO, mercado);
        compra(cartao, "80.00", 1, HOJE, JANEIRO, mercado);
        compra(cartao, "-10.00", 1, HOJE, JANEIRO, lazer);

        assertThat(linhas(JANEIRO))
                .containsExactly(tuple("Lazer", "0.00", "10.00"), tuple("Mercado", "0.00", "-30.00"));
    }

    @Test
    void somaDoPagoIgualAsDespesasDoMes() {
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        despesa("-100.00", mercado);
        despesa("-35.00", null);
        receita("5000.00");
        compra(cartao, "-200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO, mercado);
        compra(cartao, "-90.00", 3, LocalDate.of(2026, 12, 2), DEZEMBRO, lazer);
        compra(cartao, "20.00", 1, LocalDate.of(2026, 12, 3), DEZEMBRO, lazer);
        pagar.executar(cartao, DEZEMBRO, HOJE, nubank, new BigDecimal("-210.00"), false);

        BigDecimal pago = gastos.executar(DEZEMBRO).stream()
                .map(GastoDaCategoriaDto::pago)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        MesDto dezembro = meses.executar(Year.of(2026)).get(11);

        assertThat(pago).isEqualByComparingTo("345.00").isEqualByComparingTo(dezembro.despesas());
    }

    @Test
    void receitaNaoEntra() {
        receita("5000.00");
        naConta("Freela", "500.00", 20, DEZEMBRO, null);

        assertThat(gastos.executar(DEZEMBRO)).isEmpty();
    }

    // ---------- categorias ----------

    @Test
    void semCategoriaEArquivadaTemLinhaPropria() {
        UUID antiga = cenario.categoria("Antiga", TipoCategoria.DESPESA);
        despesa("-45.00", antiga);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(antiga);
        despesa("-20.00", null);
        naConta("Taxa", "-25.00", 20, DEZEMBRO, null);
        despesa("-10.00", mercado);

        // Antiga e Sem categoria empatam em 45: o "Sem categoria" vem depois
        assertThat(linhas(DEZEMBRO))
                .containsExactly(
                        tuple("Antiga", "45.00", "0.00"),
                        tuple(null, "20.00", "25.00"),
                        tuple("Mercado", "10.00", "0.00"));
    }

    @Test
    void daMaiorSomaParaAMenor() {
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        UUID casa = cenario.categoria("Casa", TipoCategoria.DESPESA);
        despesa("-10.00", mercado);
        naConta("Cinema", "-50.00", 20, DEZEMBRO, lazer);
        despesa("-20.00", casa);
        naConta("Luz", "-15.00", 20, DEZEMBRO, casa);

        assertThat(linhas(DEZEMBRO)).extracting(t -> t.toList().get(0)).containsExactly("Lazer", "Casa", "Mercado");
    }

    @Test
    void atrasadoDeOutroMesFicaNoMesEmQueVenceu() {
        naConta("Aluguel", "-100.00", 20, NOVEMBRO, mercado);

        assertThat(linhas(NOVEMBRO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
        assertThat(linhas(DEZEMBRO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
        assertThat(linhas(JANEIRO)).containsExactly(tuple("Mercado", "0.00", "100.00"));
    }

    @Test
    void ateVinteEQuatroMesesAFrente() {
        assertThat(gastos.executar(DEZEMBRO.plusMonths(24))).isEmpty();

        assertThatThrownBy(() -> gastos.executar(DEZEMBRO.plusMonths(25)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Escolha um mês até 24 meses à frente.");
    }

    @Test
    void nadaDeOutroUsuario() {
        despesa("-100.00", mercado);
        naConta("Feira", "-80.00", 20, DEZEMBRO, mercado);
        compra(cartao, "-50.00", 1, HOJE, JANEIRO, mercado);

        cenario.entrarComo(cenario.bia);

        assertThat(gastos.executar(DEZEMBRO)).isEmpty();
        assertThat(gastos.executar(JANEIRO)).isEmpty();
    }

    // ---------- auxiliares ----------

    /** Nome da categoria, pago e previsto de cada linha, em ordem. */
    private List<Tuple> linhas(YearMonth mes) {
        return gastos.executar(mes).stream()
                .map(g -> tuple(
                        g.categoria() == null ? null : g.categoria().nome(),
                        g.pago().toPlainString(),
                        g.previsto().toPlainString()))
                .toList();
    }

    private void despesa(String valor, UUID categoria) {
        lancar.executar(nubank, TipoLancamento.DESPESA, new BigDecimal(valor), HOJE, null, categoria, false);
    }

    private void receita(String valor) {
        lancar.executar(nubank, TipoLancamento.RECEITA, new BigDecimal(valor), HOJE, null, null, false);
    }

    private UUID naConta(String nome, String valor, int dia, YearMonth inicio, UUID categoria) {
        Recorrencia recorrencia = recorrencia(nome, valor, nubank, null, categoria, dia, inicio);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    private UUID noCartao(String nome, String valor, int dia, YearMonth inicio, UUID categoria) {
        Recorrencia recorrencia = recorrencia(nome, valor, null, cartao, categoria, dia, inicio);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    /** Pelo reconstituir: o caso de uso não aceita início antes do mês atual, e os atrasados precisam dele. */
    private Recorrencia recorrencia(
            String nome, String valor, UUID conta, UUID doCartao, UUID categoria, int dia, YearMonth inicio) {
        BigDecimal reais = new BigDecimal(valor);
        TipoMovimento tipo = reais.signum() > 0 ? TipoMovimento.RECEITA : TipoMovimento.DESPESA;
        return Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                conta,
                doCartao,
                categoria,
                nome,
                tipo,
                reais,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(dia),
                inicio,
                null,
                CenarioContas.AGORA);
    }

    private UUID guardarCartao(String nome, int fechamento, int vencimento, YearMonth primeira) {
        UUID id = UUID.randomUUID();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(fechamento), RegraDeData.diaFixo(vencimento));
        cenario.cartoes.salvar(
                Cartao.reconstituir(id, cenario.ana, nome, nubank, null, regras, primeira, false, CenarioContas.AGORA));
        return id;
    }

    private void compra(UUID doCartao, String valor, int parcelas, LocalDate data, YearMonth fatura, UUID categoria) {
        Cartao guardado = cenario.cartoes.guardado(doCartao).orElseThrow();
        Categoria daCompra = categoria == null
                ? null
                : cenario.categorias
                        .buscarPorIds(List.of(categoria), cenario.ana)
                        .getFirst();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        cenario.compras.salvar(
                Compra.criar(guardado, tipo, reais, parcelas, data, null, daCompra, fatura, true, HOJE, cenario.clock));
    }
}
