package br.com.contai.application.fatura.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.FaturaResumidaDto;
import br.com.contai.application.cartao.usecase.ArquivarCartaoUseCase;
import br.com.contai.application.cartao.usecase.CriarCompraUseCase;
import br.com.contai.application.cartao.usecase.EditarCartaoUseCase;
import br.com.contai.application.cartao.usecase.EditarCompraUseCase;
import br.com.contai.application.cartao.usecase.ExcluirCompraUseCase;
import br.com.contai.application.cartao.usecase.FaturaDaCompraUseCase;
import br.com.contai.application.cartao.usecase.ListarCartoesUseCase;
import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.categoria.usecase.TotaisDoMesUseCase;
import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.application.investimento.usecase.CalculadoraDeInvestimentos;
import br.com.contai.application.painel.dto.GastoDaCategoriaDto;
import br.com.contai.application.painel.usecase.CompromissosPendentes;
import br.com.contai.application.painel.usecase.GastosPorCategoriaUseCase;
import br.com.contai.application.painel.usecase.ProximosVencimentosUseCase;
import br.com.contai.application.painel.usecase.SaldosDoPainelUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoNoCartaoUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * O crédito de uma fatura abate a seguinte (issue #247, ADR 0027). Hoje é 14/12/2026, e o cartão fecha 10 e vence 17,
 * com limite de 5.000: as faturas de 09/2026 a 12/2026 já fecharam, e a aberta é a de 01/2027. A conta foi informada em
 * 01/09, com 9.000.
 */
class CreditoDaFaturaTest {

    private static final YearMonth SETEMBRO = YearMonth.of(2026, 9);
    private static final YearMonth OUTUBRO = YearMonth.of(2026, 10);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final String CREDITO_DE_OUTUBRO_USADO =
            "O crédito da fatura de 10/2026 já foi usado na de 11/2026, que está paga. Para corrigir, exclua o pagamento.";
    private static final String OUTUBRO_FICARIA_COM_CREDITO =
            "A fatura de 10/2026 ficaria com crédito, que abateria a de 11/2026, já paga. Para continuar, exclua o"
                    + " pagamento dela.";

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "9000.00", LocalDate.of(2026, 9, 1));
    private final UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
    private final UUID viagem = cenario.categoria("Viagem", TipoCategoria.DESPESA);
    private final UUID cartao = guardarCartao("Nubank");

    private final MontadorDeFatura montador = new MontadorDeFatura(
            cenario.compras,
            cenario.categorias,
            cenario.faturas,
            cenario.lancamentos,
            cenario.contas,
            cenario.calendario);
    private final BuscarFaturaUseCase buscar =
            new BuscarFaturaUseCase(cenario.cartoesDoUsuario, cenario.comprasDoUsuario, montador);
    private final ListarFaturasUseCase listar = new ListarFaturasUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.compras, cenario.calendario);
    private final AjustarDatasDaFaturaUseCase ajustar = new AjustarDatasDaFaturaUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.compras,
            cenario.faturas,
            montador,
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
    private final CriarCompraUseCase criar = new CriarCompraUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.calendario,
            cenario.clock);
    private final EditarCompraUseCase editar = new EditarCompraUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.calendario);
    private final ExcluirCompraUseCase excluir =
            new ExcluirCompraUseCase(cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.compras);
    private final ArquivarCartaoUseCase arquivar = new ArquivarCartaoUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.cartoes, cenario.compras, cenario.calendario);
    private final ConfirmarPrevistoNoCartaoUseCase confirmarNoCartao = new ConfirmarPrevistoNoCartaoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.ocorrencias,
            cenario.calendario,
            cenario.clock);
    private final TotaisDoMesUseCase totais = new TotaisDoMesUseCase(
            cenario.lancamentos, cenario.categorias, cenario.comprasPagas, cenario.usuarioLogado);
    private final CompromissosPendentes compromissos = new CompromissosPendentes(
            cenario.recorrencias,
            cenario.ocorrencias,
            cenario.cartoes,
            cenario.compras,
            cenario.faturas,
            cenario.usuarioLogado);
    private final GastosPorCategoriaUseCase gastos = new GastosPorCategoriaUseCase(
            totais, compromissos, cenario.categorias, cenario.usuarioLogado, cenario.calendario);
    private final SaldosDoPainelUseCase saldos = new SaldosDoPainelUseCase(
            cenario.contas,
            cenario.lancamentos,
            new CalculadoraDeInvestimentos(cenario.lancamentos, cenario.valoresInformados),
            compromissos,
            cenario.usuarioLogado,
            cenario.calendario);

    // ---------- o total ----------

    @Test
    void creditoAtravessaDoisMeses() {
        exemploDaIssue();

        fatura(OUTUBRO, "0.00", "1083.32", SituacaoFatura.SEM_COBRANCA);
        fatura(NOVEMBRO, "1083.32", "16.66", SituacaoFatura.SEM_COBRANCA);
        fatura(DEZEMBRO, "16.66", "-1050.00", SituacaoFatura.FECHADA);
        fatura(JANEIRO, "0.00", "0.00", SituacaoFatura.ABERTA);
    }

    @ParameterizedTest
    @CsvSource({
        "80.00, 80.00, -20.00, ATRASADA, 0.00",
        "100.00, 100.00, 0.00, SEM_COBRANCA, 0.00",
        "130.00, 130.00, 30.00, SEM_COBRANCA, 30.00"
    })
    void creditoMenorIgualEMaiorQueASeguinte(
            String estorno, String recebido, String total, SituacaoFatura situacao, String sobra) {
        compra(cartao, estorno, OUTUBRO, viagem);
        compra(cartao, "-100.00", NOVEMBRO, mercado);

        fatura(NOVEMBRO, recebido, total, situacao);
        assertThat(buscar.executar(cartao, DEZEMBRO).creditoAnterior()).isEqualTo(new BigDecimal(sobra));
    }

    @Test
    void creditoDaAbertaJaApareceNaFuturaENumMesSemCompras() {
        compra(cartao, "50.00", JANEIRO, viagem);

        fatura(JANEIRO, "0.00", "50.00", SituacaoFatura.ABERTA);
        fatura(FEVEREIRO, "50.00", "50.00", SituacaoFatura.FUTURA);
        fatura(YearMonth.of(9999, 12), "50.00", "50.00", SituacaoFatura.FUTURA);
    }

    @Test
    void dividaNaoPassaParaASeguinte() {
        compra(cartao, "-100.00", OUTUBRO, mercado);
        compra(cartao, "-30.00", NOVEMBRO, mercado);

        fatura(NOVEMBRO, "0.00", "-30.00", SituacaoFatura.ATRASADA);
    }

    // ---------- pagar ----------

    @Test
    void pagarAAbatidaTiraOValorAbatidoEExcluirOPagamentoReabreComOMesmoTotal() {
        exemploDaIssue();
        recusa(
                "O total da fatura mudou. Recarregue a página e confira antes de pagar.",
                () -> pagar(DEZEMBRO, "-1066.66"));
        recusa("Esta fatura não tem nada a pagar.", () -> pagar(NOVEMBRO, "16.66"));

        UUID pagamento = pagar(DEZEMBRO, "-1050.00");

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("7950.00");
        fatura(DEZEMBRO, "16.66", "-1050.00", SituacaoFatura.PAGA);
        // A paga não passa nada adiante, e quita as duas de antes
        fatura(JANEIRO, "0.00", "0.00", SituacaoFatura.ABERTA);
        assertThat(listar.executar(cartao).stream().map(FaturaResumidaDto::quitadaNaFatura))
                .containsExactly(null, DEZEMBRO, DEZEMBRO, null, null);

        excluirPagamento(pagamento, DEZEMBRO);

        fatura(DEZEMBRO, "16.66", "-1050.00", SituacaoFatura.FECHADA);
        assertThat(buscar.executar(cartao, OUTUBRO).quitadaNaFatura()).isNull();
    }

    // ---------- a paga não muda ----------

    @Test
    void faturaComCreditoUsadoNaoMudaMais() {
        UUID estorno = compra(cartao, "80.00", OUTUBRO, viagem);
        UUID parcelada = compra(cartao, "-30.00", 1, SETEMBRO, mercado);
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        pagar(NOVEMBRO, "-20.00");
        LocalDate dia = LocalDate.of(2026, 10, 5);

        recusa(CREDITO_DE_OUTUBRO_USADO, () -> criar(TipoCompra.COMPRA, "-5.00", dia, null));
        recusa(CREDITO_DE_OUTUBRO_USADO, () -> criar(TipoCompra.ESTORNO, "5.00", dia, null));
        recusa(CREDITO_DE_OUTUBRO_USADO, () -> editar(estorno, "80.00", 1, OUTUBRO));
        // Mais parcelas também alcançariam outubro
        recusa(CREDITO_DE_OUTUBRO_USADO, () -> editar(parcelada, "-30.00", 2, SETEMBRO));
        recusa(CREDITO_DE_OUTUBRO_USADO, () -> excluir.executar(estorno));
        recusa(CREDITO_DE_OUTUBRO_USADO, () -> ajustar.executar(cartao, OUTUBRO, LocalDate.of(2026, 10, 13), null));
        UUID netflix = netflix("-5.00", OUTUBRO);
        recusa(
                CREDITO_DE_OUTUBRO_USADO,
                () -> confirmarNoCartao.executar(netflix, OUTUBRO, new BigDecimal("-5.00"), dia, cartao));

        fatura(NOVEMBRO, "80.00", "-20.00", SituacaoFatura.PAGA);
        assertThat(opcoes(dia)).containsExactly(SETEMBRO);
    }

    @Test
    void faturaZeradaQuitadaJuntoTambemNaoMudaENaoFalaEmCredito() {
        UUID passagem = compra(cartao, "-50.00", OUTUBRO, viagem);
        compra(cartao, "50.00", OUTUBRO, viagem);
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        pagar(NOVEMBRO, "-100.00");

        recusa(
                "A fatura de 10/2026 foi quitada junto com a de 11/2026, que está paga. Para corrigir, exclua o"
                        + " pagamento.",
                () -> excluir.executar(passagem));
    }

    @Test
    void faturaVaziaAntesDeUmaPagaAceitaCompraMasNaoEstorno() {
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        pagar(NOVEMBRO, "-100.00");
        LocalDate dia = LocalDate.of(2026, 10, 5);

        criar(TipoCompra.COMPRA, "-5.00", dia, null);

        fatura(OUTUBRO, "0.00", "-5.00", SituacaoFatura.ATRASADA);
        fatura(NOVEMBRO, "0.00", "-100.00", SituacaoFatura.PAGA);
        recusa(OUTUBRO_FICARIA_COM_CREDITO, () -> criar(TipoCompra.ESTORNO, "6.00", dia, null));
    }

    @Test
    void faturaAtrasadaAntesDeUmaPagaMudaSoEnquantoContinuaDevendo() {
        UUID cara = compra(cartao, "-200.00", OUTUBRO, mercado);
        UUID estorno = compra(cartao, "50.00", OUTUBRO, viagem);
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        pagar(NOVEMBRO, "-100.00");

        criar(TipoCompra.ESTORNO, "30.00", LocalDate.of(2026, 10, 5), null);
        editar(cara, "-150.00", 1, OUTUBRO);
        fatura(OUTUBRO, "0.00", "-70.00", SituacaoFatura.ATRASADA);

        recusa(OUTUBRO_FICARIA_COM_CREDITO, () -> excluir.executar(cara));
        recusa(OUTUBRO_FICARIA_COM_CREDITO, () -> editar(cara, "-10.00", 1, OUTUBRO));
        recusa(OUTUBRO_FICARIA_COM_CREDITO, () -> editar(estorno, "500.00", 1, OUTUBRO));
        fatura(NOVEMBRO, "0.00", "-100.00", SituacaoFatura.PAGA);
    }

    @Test
    void mudarAsDatasDoCartaoNaoMoveOQueMudariaAPaga() {
        LocalDate dia8 = LocalDate.of(2026, 10, 8);
        UUID estorno = guardar(cartao, "80.00", 1, OUTUBRO, viagem, dia8, false);
        // Sai de setembro para outubro com a data nova, e outubro já deu o crédito para novembro
        UUID doDia8 = guardar(cartao, "-30.00", 1, SETEMBRO, mercado, LocalDate.of(2026, 9, 8), false);
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        pagar(NOVEMBRO, "-20.00");

        editarDatas(5);

        assertThat(primeiraFatura(estorno)).isEqualTo(OUTUBRO);
        assertThat(primeiraFatura(doDia8)).isEqualTo(SETEMBRO);
        fatura(NOVEMBRO, "80.00", "-20.00", SituacaoFatura.PAGA);
    }

    @Test
    void mudarAsDatasNaoTiraACompraQueSeguraODaAtrasada() {
        // Com o fechamento no dia 16, iria para outubro, e novembro ficaria com 40 de crédito para a de dezembro, já
        // paga
        UUID presa = guardar(cartao, "-90.00", 1, NOVEMBRO, mercado, LocalDate.of(2026, 10, 12), false);
        compra(cartao, "40.00", NOVEMBRO, viagem);
        UUID solta = guardar(cartao, "-10.00", 1, OUTUBRO, mercado, LocalDate.of(2026, 9, 12), false);
        compra(cartao, "-100.00", DEZEMBRO, mercado);
        pagar(DEZEMBRO, "-100.00");

        editarDatas(16);

        assertThat(primeiraFatura(presa)).isEqualTo(NOVEMBRO);
        assertThat(primeiraFatura(solta)).isEqualTo(SETEMBRO);
        fatura(DEZEMBRO, "0.00", "-100.00", SituacaoFatura.PAGA);
    }

    // ---------- limite e arquivar ----------

    @Test
    void limiteContaOCreditoUmaVezSoENaoMudaQuandoAFaturaFecha() {
        compra(cartao, "300.00", JANEIRO, viagem);
        compra(cartao, "-100.00", FEVEREIRO, mercado);

        // 5.000 + 300 − 100, a soma dos itens, como era antes de o crédito abater a seguinte
        assertThat(limiteEm(HOJE)).isEqualByComparingTo("5200.00");
        LocalDate janeiroFechada = LocalDate.of(2027, 1, 20);
        assertThat(limiteEm(janeiroFechada)).isEqualByComparingTo("5200.00");
        LocalDate asDuasFechadas = LocalDate.of(2027, 2, 20);
        assertThat(limiteEm(asDuasFechadas)).isEqualByComparingTo("5200.00");
    }

    @Test
    void limiteComDividaAntigaCreditoNoMeioEPagamento() {
        compra(cartao, "-200.00", OUTUBRO, mercado);
        compra(cartao, "80.00", NOVEMBRO, viagem);
        compra(cartao, "-100.00", DEZEMBRO, mercado);
        assertThat(limiteEm(HOJE)).isEqualByComparingTo("4780.00");

        pagar(DEZEMBRO, "-20.00");

        assertThat(limiteEm(HOJE)).isEqualByComparingTo("4800.00");
    }

    @Test
    void faturaCobertaNaoImpedeArquivar() {
        compra(cartao, "100.00", NOVEMBRO, viagem);
        compra(cartao, "-100.00", DEZEMBRO, mercado);

        arquivar.executar(cartao);

        assertThat(cenario.cartoes.guardado(cartao).orElseThrow().isArquivado()).isTrue();
    }

    // ---------- painel ----------

    @Test
    void somaPorCategoriaFechaComODespesasDoMesENadaContaDuasVezes() {
        exemploDaIssue();
        pagar(DEZEMBRO, "-1050.00");

        BigDecimal soma =
                totais.executar(DEZEMBRO).stream().map(TotalDoMesDto::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(soma).isEqualByComparingTo("-1050.00");
        for (YearMonth mes : List.of(OUTUBRO, NOVEMBRO, DEZEMBRO)) {
            assertThat(gastos.executar(mes))
                    .allSatisfy(gasto -> assertThat(gasto.previsto()).isEqualByComparingTo("0.00"));
        }
    }

    @Test
    void cadaPagamentoLevaSoOQueQuitou() {
        compra(cartao, "20.00", SETEMBRO, viagem);
        compra(cartao, "-50.00", OUTUBRO, mercado);
        compra(cartao, "10.00", NOVEMBRO, viagem);
        compra(cartao, "-60.00", DEZEMBRO, mercado);
        pagar.executar(cartao, OUTUBRO, LocalDate.of(2026, 11, 3), conta, new BigDecimal("-30.00"), false);
        pagar(DEZEMBRO, "-50.00");

        assertThat(totais.executar(NOVEMBRO).stream().map(TotalDoMesDto::total))
                .containsExactly(new BigDecimal("-50.00"), new BigDecimal("20.00"));
        assertThat(totais.executar(DEZEMBRO).stream().map(TotalDoMesDto::total))
                .containsExactly(new BigDecimal("-60.00"), new BigDecimal("10.00"));
    }

    @Test
    void itensDaSemCobrancaFicamNoPrevistoAteSeremQuitados() {
        exemploDaIssue();

        List<GastoDaCategoriaDto> outubro = gastos.executar(OUTUBRO);

        assertThat(outubro).hasSize(1);
        assertThat(outubro.getFirst().previsto()).isEqualByComparingTo("-1083.32");
    }

    @Test
    void saldoPrevistoEVencimentosUsamOTotalAbatido() {
        exemploDaIssue();

        assertThat(saldos.executar(DEZEMBRO).previsto().faturas()).isEqualByComparingTo("-1050.00");
        assertThat(saldos.executar(DEZEMBRO).previsto().saldo()).isEqualByComparingTo("7950.00");
        var vencimentos = new ProximosVencimentosUseCase(
                        compromissos,
                        cenario.contas,
                        cenario.cartoes,
                        cenario.categorias,
                        cenario.usuarioLogado,
                        cenario.calendario)
                .executar();
        assertThat(vencimentos).hasSize(1);
        assertThat(vencimentos.getFirst().vencimento().valor()).isEqualByComparingTo("-1050.00");
    }

    @Test
    void recorrenciaNaoConfirmadaDiminuiOCreditoQuePassaAdiante() {
        compra(cartao, "100.00", JANEIRO, viagem);
        compra(cartao, "-150.00", FEVEREIRO, mercado);
        // Todo dia 5: a de janeiro consome 40 do crédito, e a de fevereiro soma na de fevereiro
        netflix("-40.00", JANEIRO);

        // 100 − 40 = 60 de crédito; 60 − 150 − 40 = −130
        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("0.00");
        assertThat(saldos.executar(FEVEREIRO).previsto().faturas()).isEqualByComparingTo("-130.00");
    }

    @Test
    void recorrenciaDeUmaFaturaQuitadaContaNaAtual() {
        compra(cartao, "80.00", OUTUBRO, viagem);
        compra(cartao, "-100.00", NOVEMBRO, mercado);
        recorrencia("Assinatura", "-7.00", OUTUBRO, OUTUBRO);
        pagar(NOVEMBRO, "-20.00");

        assertThat(saldos.executar(DEZEMBRO).previsto().faturas()).isEqualByComparingTo("0.00");
        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("-7.00");
    }

    // ---------- isolamento ----------

    @Test
    void creditoNaoPassaParaOutroCartaoNemOutroUsuario() {
        UUID outro = guardarCartao("Inter");
        compra(cartao, "500.00", OUTUBRO, viagem);
        compra(outro, "-100.00", NOVEMBRO, mercado);

        assertThat(buscar.executar(outro, NOVEMBRO).total()).isEqualByComparingTo("-100.00");

        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Conta da Bia", "100.00");
        UUID daBia = cenario.cartao("Cartão da Bia", contaDaBia);
        assertThat(buscar.executar(daBia, JANEIRO).creditoAnterior()).isEqualByComparingTo("0.00");
        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("0.00");
    }

    // ---------- auxiliares ----------

    /** Os números da issue, três meses antes: 1.083,32 a favor, e duas de 1.066,66. */
    private void exemploDaIssue() {
        compra(cartao, "1083.32", OUTUBRO, viagem);
        compra(cartao, "-1066.66", NOVEMBRO, mercado);
        compra(cartao, "-1066.66", DEZEMBRO, mercado);
    }

    private void fatura(YearMonth mes, String credito, String total, SituacaoFatura situacao) {
        FaturaDto fatura = buscar.executar(cartao, mes);
        assertThat(fatura.creditoAnterior()).isEqualTo(new BigDecimal(credito));
        assertThat(fatura.total()).isEqualTo(new BigDecimal(total));
        assertThat(fatura.situacao()).isEqualTo(situacao);
    }

    private UUID guardarCartao(String nome) {
        UUID id = UUID.randomUUID();
        BigDecimal limite = new BigDecimal("5000.00");
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, cenario.ana, nome, conta, limite, regras(10), SETEMBRO, false, CenarioContas.AGORA));
        return id;
    }

    private static RegrasDoCartao regras(int fecha) {
        return new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(17));
    }

    private void editarDatas(int fecha) {
        new EditarCartaoUseCase(
                        cenario.cartoesDoUsuario,
                        cenario.comprasDoUsuario,
                        cenario.contasDoUsuario,
                        cenario.cartoes,
                        cenario.compras,
                        cenario.faturas,
                        cenario.calendario)
                .executar(cartao, "Nubank", regras(fecha), conta, null);
    }

    private UUID compra(UUID doCartao, String valor, YearMonth fatura, UUID categoria) {
        return compra(doCartao, valor, 1, fatura, categoria);
    }

    /** Feita no dia 5 do mês da fatura, ou hoje se esse dia ainda não chegou. */
    private UUID compra(UUID doCartao, String valor, int parcelas, YearMonth fatura, UUID categoria) {
        LocalDate dia5 = fatura.atDay(5);
        return guardar(doCartao, valor, parcelas, fatura, categoria, dia5.isAfter(HOJE) ? HOJE : dia5, true);
    }

    private UUID guardar(
            UUID doCartao,
            String valor,
            int parcelas,
            YearMonth fatura,
            UUID categoria,
            LocalDate data,
            boolean escolhida) {
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        UUID id = UUID.randomUUID();
        cenario.compras.salvar(Compra.reconstituir(
                id,
                cenario.ana,
                doCartao,
                tipo,
                reais,
                parcelas,
                0,
                data,
                null,
                categoria,
                fatura,
                escolhida,
                CenarioContas.AGORA));
        return id;
    }

    private void criar(TipoCompra tipo, String valor, LocalDate data, YearMonth fatura) {
        criar.executar(cartao, tipo, new BigDecimal(valor), 1, data, null, mercado, fatura);
    }

    private void editar(UUID compra, String valor, int parcelas, YearMonth fatura) {
        LocalDate data = cenario.compras.guardada(compra).orElseThrow().getData();
        editar.executar(compra, new BigDecimal(valor), parcelas, data, "Outra", mercado, fatura);
    }

    private UUID netflix(String valor, YearMonth inicio) {
        return recorrencia("Netflix", valor, inicio, null);
    }

    /** Todo dia 5, no cartão. */
    private UUID recorrencia(String nome, String valor, YearMonth inicio, YearMonth fim) {
        UUID id = UUID.randomUUID();
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                id,
                cenario.ana,
                null,
                cartao,
                null,
                nome,
                TipoMovimento.DESPESA,
                new BigDecimal(valor),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(5),
                inicio,
                fim,
                CenarioContas.AGORA));
        return id;
    }

    private UUID pagar(YearMonth mes, String total) {
        return pagar.executar(cartao, mes, HOJE, conta, new BigDecimal(total), false)
                .id();
    }

    /** Direto nos repositórios: no banco, excluir o lançamento solta a fatura pela chave estrangeira. */
    private void excluirPagamento(UUID pagamento, YearMonth mes) {
        cenario.lancamentos.excluir(
                cenario.lancamentos.buscarPorId(pagamento, cenario.ana).orElseThrow());
        var paga = cenario.faturas.buscar(cartao, mes, cenario.ana).orElseThrow();
        cenario.faturas.salvar(paga.comPagamento(null));
    }

    private List<YearMonth> opcoes(LocalDate data) {
        return new FaturaDaCompraUseCase(
                        cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.compras, cenario.calendario)
                .executar(cartao, data).opcoes().stream()
                        .map(opcao -> opcao.mesReferencia())
                        .toList();
    }

    private YearMonth primeiraFatura(UUID compra) {
        return cenario.compras.guardada(compra).orElseThrow().getPrimeiraFatura();
    }

    private BigDecimal limiteEm(LocalDate dia) {
        Clock naqueleDia = Clock.fixed(dia.atTime(12, 0).atZone(Calendario.FUSO).toInstant(), ZoneOffset.UTC);
        return new ListarCartoesUseCase(
                        cenario.cartoes,
                        cenario.contas,
                        cenario.compras,
                        cenario.faturas,
                        cenario.usuarioLogado,
                        new Calendario(naqueleDia))
                .executar(false)
                .getFirst()
                .limiteDisponivel();
    }

    private static void recusa(String mensagem, Runnable comando) {
        assertThatThrownBy(comando::run)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }
}
