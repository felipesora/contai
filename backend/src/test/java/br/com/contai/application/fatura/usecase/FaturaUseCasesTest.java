package br.com.contai.application.fatura.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.cartao.dto.FaturaResumidaDto;
import br.com.contai.application.cartao.usecase.ArquivarCartaoUseCase;
import br.com.contai.application.cartao.usecase.EditarCartaoUseCase;
import br.com.contai.application.cartao.usecase.ListarCartoesUseCase;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Hoje é 14/12/2026 e o cartão fecha 10 e vence 17, com limite de 1.000: a fatura de 12/2026 fechou em 10/12 e vence em
 * 17/12, e a aberta é a de 01/2027, que fecha em 11/01. A conta foi informada em 01/12, com 5.000.
 */
class FaturaUseCasesTest {

    private static final LocalDate DIA_10 = LocalDate.of(2026, 12, 10);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "5000.00", LocalDate.of(2026, 12, 1));
    private final UUID cartao = guardarCartao(regras(10, 17));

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
    private final ArquivarCartaoUseCase arquivar = new ArquivarCartaoUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.cartoes, cenario.compras, cenario.calendario);
    private final ListarCartoesUseCase listarCartoes = new ListarCartoesUseCase(
            cenario.cartoes,
            cenario.contas,
            cenario.compras,
            cenario.faturas,
            cenario.usuarioLogado,
            cenario.calendario);

    // ---------- ver ----------

    @Test
    void faturaMostraAParcelaEOTotalDaCompra() {
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        compra("-300.00", 3, HOJE, DEZEMBRO, true);
        Compra nova = compra("-50.00", 1, HOJE, JANEIRO, false);
        nova.trocarCategoria(cenario.categorias.guardada(mercado).orElseThrow());
        cenario.compras.salvar(nova);

        FaturaDto fatura = buscar.executar(cartao, JANEIRO);

        assertThat(fatura.situacao()).isEqualTo(SituacaoFatura.ABERTA);
        assertThat(fatura.total()).isEqualByComparingTo("-150.00");
        assertThat(fatura.pagamento()).isNull();
        assertThat(fatura.itens()).hasSize(2);
        FaturaDto.Item parcelada = item(fatura, "-300.00");
        assertThat(parcelada.parcela()).isEqualTo(2);
        assertThat(parcelada.parcelas()).isEqualTo(3);
        assertThat(parcelada.valor()).isEqualByComparingTo("-100.00");
        assertThat(parcelada.categoria()).isNull();
        assertThat(parcelada.primeiraFatura()).isEqualTo(DEZEMBRO);
        assertThat(parcelada.faturaEscolhida()).isTrue();
        assertThat(item(fatura, "-50.00").categoria()).isEqualTo(new FaturaDto.Categoria(mercado, "Mercado"));
    }

    @Test
    void itensVemDoMaisNovoParaOMaisAntigo() {
        compra("-1.00", 1, DIA_10, JANEIRO, false);
        compra("-3.00", 1, HOJE, JANEIRO, false);
        compra("-2.00", 1, LocalDate.of(2026, 12, 12), JANEIRO, false);

        List<FaturaDto.Item> itens = buscar.executar(cartao, JANEIRO).itens();

        assertThat(itens.get(0).valor()).isEqualByComparingTo("-3.00");
        assertThat(itens.get(1).valor()).isEqualByComparingTo("-2.00");
        assertThat(itens.get(2).valor()).isEqualByComparingTo("-1.00");
    }

    @Test
    void listaVaiDaPrimeiraAteAUltimaComParcelas() {
        assertThat(meses()).isEqualTo(List.of(DEZEMBRO, JANEIRO));

        compra("-300.00", 2, HOJE, JANEIRO, false);

        assertThat(meses()).isEqualTo(List.of(DEZEMBRO, JANEIRO, FEVEREIRO));
    }

    @Test
    void faturaAntesDaPrimeiraE404() {
        naoEncontrado(() -> buscar.executar(cartao, NOVEMBRO));
        naoEncontrado(() -> ajustar.executar(cartao, NOVEMBRO, null, null));
        naoEncontrado(() -> pagar(NOVEMBRO, HOJE, conta, "-1.00"));
    }

    // ---------- pagar ----------

    @Test
    void pagarCriaOLancamentoEBaixaOSaldo() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);

        LancamentoDto pagamento = pagar(DEZEMBRO, HOJE, conta, "-950.00");

        assertThat(pagamento.tipo()).isEqualTo(TipoLancamento.PAGAMENTO_FATURA);
        assertThat(pagamento.valor()).isEqualByComparingTo("-950.00");
        assertThat(pagamento.descricao()).isEqualTo("Pagamento da fatura Nubank");
        assertThat(pagamento.categoria()).isNull();
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");
        FaturaDto fatura = buscar.executar(cartao, DEZEMBRO);
        assertThat(fatura.situacao()).isEqualTo(SituacaoFatura.PAGA);
        FaturaDto.Conta quePagou = new FaturaDto.Conta(conta, "Nubank conta", false);
        assertThat(fatura.pagamento()).isEqualTo(new FaturaDto.Pagamento(pagamento.id(), HOJE, quePagou));
    }

    @Test
    void pagamentoAntesDoSaldoInformadoNaoMudaOSaldo() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        UUID inter = cenario.conta("Inter", "2000.00");

        pagar(DEZEMBRO, DIA_10, inter, "-950.00");

        assertThat(cenario.saldo(inter)).isEqualByComparingTo("2000.00");
    }

    @ParameterizedTest
    @CsvSource({"true, 2000.00", "false, 1050.00"})
    void pagamentoNoDiaDoSaldoInformadoSegueAResposta(boolean incluido, String saldo) {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        UUID inter = cenario.conta("Inter", "2000.00");

        pagar.executar(cartao, DEZEMBRO, HOJE, inter, new BigDecimal("-950.00"), incluido);

        assertThat(cenario.saldo(inter)).isEqualByComparingTo(saldo);
    }

    @Test
    void naoPagaFaturaSemCobrancaAbertaFuturaNemPaga() {
        recusa("Esta fatura não tem nada a pagar.", () -> pagar(DEZEMBRO, HOJE, conta, "0.00"));
        compra("-100.00", 3, HOJE, DEZEMBRO, true);
        String naoFechou = "Só dá para pagar a fatura depois que ela fecha.";
        recusa(naoFechou, () -> pagar(JANEIRO, HOJE, conta, "-33.33"));
        recusa(naoFechou, () -> pagar(FEVEREIRO, HOJE, conta, "-33.33"));

        pagar(DEZEMBRO, HOJE, conta, "-33.34");

        recusa("Esta fatura já foi paga.", () -> pagar(DEZEMBRO, HOJE, conta, "-33.34"));
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(2);
    }

    @Test
    void naoPagaComTotalDesatualizado() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);

        String mensagem = "O total da fatura mudou. Recarregue a página e confira antes de pagar.";
        recusa(mensagem, () -> pagar(DEZEMBRO, HOJE, conta, "-900.00"));
        recusa(mensagem, () -> pagar(DEZEMBRO, HOJE, conta, "950.00"));
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void dataDoPagamentoVaiDoFechamentoAteHoje() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);

        String antes = "A data do pagamento não pode ser antes do fechamento da fatura.";
        recusa(antes, () -> pagar(DEZEMBRO, DIA_10.minusDays(1), conta, "-950.00"));
        recusa("A data não pode ser depois de hoje.", () -> pagar(DEZEMBRO, AMANHA, conta, "-950.00"));
        assertThat(pagar(DEZEMBRO, DIA_10, conta, "-950.00").data()).isEqualTo(DIA_10);
    }

    @Test
    void naoPagaComContaDeInvestimentoNemArquivada() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        UUID reserva = cenario.contaDeInvestimento("Reserva", "9000.00");
        UUID antiga = cenario.conta("Antiga", "9000.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(antiga);

        String investimento = "Uma conta de investimento não pode pagar a fatura.";
        recusa(investimento, () -> pagar(DEZEMBRO, HOJE, reserva, "-950.00"));
        recusa("A conta está arquivada.", () -> pagar(DEZEMBRO, HOJE, antiga, "-950.00"));
    }

    @Test
    void pagamentoNaoEEditadoNemTemCategoria() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        UUID id = pagar(DEZEMBRO, HOJE, conta, "-950.00").id();
        Lancamento pagamento = cenario.lancamentos.buscarPorId(id, cenario.ana).orElseThrow();

        String naoEdita = "O pagamento da fatura não é editado: exclua o pagamento e pague de novo.";
        recusa(naoEdita, () -> pagamento.editar(new BigDecimal("-1.00"), HOJE, null, null, false, HOJE));
        String semCategoria = "O pagamento da fatura não tem categoria: ela fica nas compras.";
        recusa(semCategoria, () -> pagamento.trocarCategoria(null));
    }

    // ---------- ajustar datas ----------

    @Test
    void ajustarOFechamentoMoveAsComprasQueOAppColocou() {
        LocalDate dia12 = LocalDate.of(2026, 12, 12);
        UUID doDia12 = compra("-10.00", 1, dia12, JANEIRO, false).getId();
        UUID deHoje = compra("-20.00", 1, HOJE, JANEIRO, false).getId();
        UUID escolhida = compra("-30.00", 1, dia12, JANEIRO, true).getId();

        FaturaDto ajustada = ajustar.executar(cartao, DEZEMBRO, LocalDate.of(2026, 12, 14), null);

        assertThat(ajustada.fechamentoAjustado()).isTrue();
        assertThat(ajustada.vencimentoAjustado()).isFalse();
        assertThat(ajustada.total()).isEqualByComparingTo("-10.00");
        assertThat(faturaDe(doDia12)).isEqualTo(DEZEMBRO);
        assertThat(faturaDe(deHoje)).isEqualTo(JANEIRO);
        assertThat(faturaDe(escolhida)).isEqualTo(JANEIRO);

        FaturaDto daRegra = ajustar.executar(cartao, DEZEMBRO, null, null);

        assertThat(daRegra.fechamento()).isEqualTo(DIA_10);
        assertThat(daRegra.fechamentoAjustado()).isFalse();
        assertThat(faturaDe(doDia12)).isEqualTo(JANEIRO);
    }

    @Test
    void fechamentoFicaEntreOsDasVizinhasENaoPassaDoVencimento() {
        LocalDate fechaNovembro = LocalDate.of(2026, 11, 10);
        LocalDate fechaJaneiro = LocalDate.of(2027, 1, 11);
        LocalDate longe = LocalDate.of(2027, 1, 31);
        String vizinhas =
                "O fechamento deve ficar depois de 10/11/2026 e antes de 11/01/2027, os das faturas vizinhas.";

        recusa(vizinhas, () -> ajustar.executar(cartao, DEZEMBRO, fechaNovembro, longe));
        recusa(vizinhas, () -> ajustar.executar(cartao, DEZEMBRO, fechaJaneiro, longe));
        String depois = "O fechamento não pode ser depois do vencimento.";
        recusa(depois, () -> ajustar.executar(cartao, DEZEMBRO, LocalDate.of(2026, 12, 18), null));
        recusa(depois, () -> ajustar.executar(cartao, DEZEMBRO, null, DIA_10.minusDays(1)));
        assertThat(buscar.executar(cartao, DEZEMBRO).fechamento()).isEqualTo(DIA_10);
    }

    @Test
    void faturaPagaNaoMudaDeData() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        pagar(DEZEMBRO, HOJE, conta, "-950.00");

        String mensagem = "A fatura de 12/2026 já foi paga, e as datas dela não mudam.";
        recusa(mensagem, () -> ajustar.executar(cartao, DEZEMBRO, HOJE, null));
    }

    @Test
    void mudarAsDatasDoCartaoDescartaSoOAjusteQueNaoServeMais() {
        LocalDate dia30 = LocalDate.of(2026, 12, 30);
        ajustar.executar(cartao, DEZEMBRO, null, dia30);
        ajustar.executar(cartao, JANEIRO, LocalDate.of(2027, 1, 8), null);
        EditarCartaoUseCase editar = new EditarCartaoUseCase(
                cenario.cartoesDoUsuario,
                cenario.comprasDoUsuario,
                cenario.contasDoUsuario,
                cenario.cartoes,
                cenario.compras,
                cenario.faturas,
                cenario.calendario);

        // Pela regra nova, a de 02/2027 fecha em 05/01: a de 01/2027 não pode mais fechar em 08/01
        editar.executar(cartao, "Nubank", regras(5, 2), conta, null);

        FaturaDto dezembro = buscar.executar(cartao, DEZEMBRO);
        assertThat(dezembro.vencimentoAjustado()).isTrue();
        assertThat(dezembro.vencimento()).isEqualTo(dia30);
        FaturaDto janeiro = buscar.executar(cartao, JANEIRO);
        assertThat(janeiro.fechamentoAjustado()).isFalse();
        assertThat(janeiro.fechamento()).isEqualTo(LocalDate.of(2026, 12, 7));
    }

    // ---------- lista de cartões e arquivar ----------

    @Test
    void cartaoMostraAtualAPagarELimiteDisponivel() {
        compra("-300.00", 3, DIA_10, DEZEMBRO, true);
        compra("-50.00", 1, HOJE, JANEIRO, false);

        CartaoDto antes = listarCartoes.executar(false).getFirst();
        pagar(DEZEMBRO, HOJE, conta, "-100.00");
        CartaoDto depois = listarCartoes.executar(false).getFirst();

        assertThat(antes.faturaAtual().mesReferencia()).isEqualTo(JANEIRO);
        assertThat(antes.faturaAtual().total()).isEqualByComparingTo("-150.00");
        assertThat(antes.aPagar()).hasSize(1);
        assertThat(antes.aPagar().getFirst().mesReferencia()).isEqualTo(DEZEMBRO);
        assertThat(antes.limiteDisponivel()).isEqualByComparingTo("650.00");
        assertThat(depois.aPagar()).isEmpty();
        assertThat(depois.limiteDisponivel()).isEqualByComparingTo("750.00");
    }

    @Test
    void naoArquivaComFaturaPorPagarNemComParcelaFutura() {
        String mensagem = "O cartão tem faturas por pagar, contando as parcelas futuras. Pague-as antes de arquivar.";
        compra("-200.00", 2, DIA_10, DEZEMBRO, true);
        recusa(mensagem, () -> arquivar.executar(cartao));
        pagar(DEZEMBRO, HOJE, conta, "-100.00");
        recusa(mensagem, () -> arquivar.executar(cartao));

        UUID estorno = estorno("100.00", JANEIRO);
        arquivar.executar(cartao);

        assertThat(cenario.cartoes.guardado(cartao).orElseThrow().isArquivado()).isTrue();
        assertThat(cenario.compras.guardada(estorno)).isPresent();
    }

    @Test
    void creditoEmFaturaFechadaNaoImpedeArquivar() {
        estorno("100.00", DEZEMBRO);

        arquivar.executar(cartao);

        assertThat(listarCartoes.executar(true)).hasSize(1);
    }

    // ---------- isolamento ----------

    @Test
    void faturaCartaoEContaDeOutroUsuarioSao404() {
        compra("-950.00", 1, DIA_10, DEZEMBRO, true);
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "2000.00");

        naoEncontrado(() -> buscar.executar(cartao, DEZEMBRO));
        naoEncontrado(() -> listar.executar(cartao));
        naoEncontrado(() -> ajustar.executar(cartao, DEZEMBRO, HOJE, null));
        naoEncontrado(() -> pagar(DEZEMBRO, HOJE, contaDaBia, "-950.00"));
        cenario.entrarComo(cenario.ana);
        naoEncontrado(() -> pagar(DEZEMBRO, HOJE, contaDaBia, "-950.00"));
    }

    // ---------- auxiliares ----------

    private UUID guardarCartao(RegrasDoCartao regras) {
        UUID id = UUID.randomUUID();
        BigDecimal limite = new BigDecimal("1000.00");
        Instant agora = CenarioContas.AGORA;
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, cenario.ana, "Nubank", conta, limite, regras, DEZEMBRO, false, agora));
        return id;
    }

    private static RegrasDoCartao regras(int fecha, int vence) {
        return new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
    }

    private Compra compra(String valor, int parcelas, LocalDate data, YearMonth fatura, boolean escolhida) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        Compra compra = Compra.criar(
                doCartao, tipo, reais, parcelas, data, null, null, fatura, escolhida, HOJE, cenario.clock);
        cenario.compras.salvar(compra);
        return compra;
    }

    private UUID estorno(String valor, YearMonth fatura) {
        return compra(valor, 1, HOJE, fatura, true).getId();
    }

    private LancamentoDto pagar(YearMonth mes, LocalDate data, UUID contaId, String total) {
        return pagar.executar(cartao, mes, data, contaId, new BigDecimal(total), false);
    }

    private YearMonth faturaDe(UUID compra) {
        return cenario.compras.guardada(compra).orElseThrow().getPrimeiraFatura();
    }

    private List<YearMonth> meses() {
        return listar.executar(cartao).stream()
                .map(FaturaResumidaDto::mesReferencia)
                .toList();
    }

    private static FaturaDto.Item item(FaturaDto fatura, String valorDaCompra) {
        BigDecimal valor = new BigDecimal(valorDaCompra);
        return fatura.itens().stream()
                .filter(item -> item.valorDaCompra().equals(valor))
                .findFirst()
                .orElseThrow();
    }

    private static void recusa(String mensagem, Runnable comando) {
        assertThatThrownBy(comando::run)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }

    private static void naoEncontrado(Runnable comando) {
        assertThatThrownBy(comando::run).isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
