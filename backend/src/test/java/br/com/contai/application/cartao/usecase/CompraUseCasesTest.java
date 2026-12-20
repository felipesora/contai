package br.com.contai.application.cartao.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.cartao.dto.FaturaDaCompraDto;
import br.com.contai.application.cartao.dto.ResumoDaFaturaDto;
import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Hoje é 14/12/2026 e o cartão fecha 5 e vence 10: a fatura aberta é a de 01/2027, a primeira dele. */
class CompraUseCasesTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);
    private static final String JANEIRO_PAGA =
            "A fatura de 01/2027 já foi paga, e as compras dela não mudam. Para corrigir, lance um estorno.";

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "100.00");
    private final UUID cartao = cenario.cartao("Nubank", conta);
    private final UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);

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
    private final TrocarCategoriaDaCompraUseCase trocarCategoria = new TrocarCategoriaDaCompraUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.categoriasDoUsuario, cenario.compras);
    private final FaturaDaCompraUseCase faturaDaCompra = new FaturaDaCompraUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.compras, cenario.calendario);
    private final EditarCartaoUseCase editarCartao = new EditarCartaoUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.contasDoUsuario,
            cenario.cartoes,
            cenario.compras,
            cenario.faturas,
            cenario.calendario);

    /** Nenhuma operação com compra cria lançamento: o dinheiro só sai da conta no pagamento (ADR 0027). */
    @AfterEach
    void saldoNaoMuda() {
        assertThat(cenario.lancamentos.todos()).hasSize(1);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    // ---------- criar ----------

    @Test
    void compraParceladaVaiParaAFaturaDaData() {
        CompraDto compra =
                criar.executar(cartao, TipoCompra.COMPRA, reais("-300.00"), 3, HOJE, " Tênis ", mercado, null);

        assertThat(compra.cartaoId()).isEqualTo(cartao);
        assertThat(compra.valor()).isEqualByComparingTo("-300.00");
        assertThat(compra.descricao()).isEqualTo("Tênis");
        assertThat(compra.categoria()).isEqualTo(new CompraDto.Categoria(mercado, "Mercado"));
        assertThat(compra.primeiraFatura()).isEqualTo(JANEIRO);
        assertThat(compra.ultimaFatura()).isEqualTo(MARCO);
        assertThat(guardada(compra.id()).getUserId()).isEqualTo(cenario.ana);
        assertThat(guardada(compra.id()).isFaturaEscolhida()).isFalse();
    }

    @Test
    void pessoaEscolheAFaturaSeguinteMasNaoUmaLonge() {
        UUID compra = criar(1, HOJE, FEVEREIRO);

        assertThat(guardada(compra).getPrimeiraFatura()).isEqualTo(FEVEREIRO);
        assertThat(guardada(compra).isFaturaEscolhida()).isTrue();
        String longe = "Pela data, a compra é da fatura de 01/2027. Escolha essa, a anterior ou a seguinte.";
        recusa(longe, () -> criar(1, HOJE, MARCO));
    }

    @Test
    void recusaCompraAntesDaPrimeiraFatura() {
        LocalDate dia1 = LocalDate.of(2026, 12, 1);
        String mensagem = "A compra cairia na fatura de 12/2026, e as faturas deste cartão começam em 01/2027.";

        recusa(mensagem, () -> criar(1, dia1, null));
        recusa(mensagem, () -> criar(1, HOJE, DEZEMBRO));
        assertThat(guardada(criar(1, dia1, JANEIRO)).getPrimeiraFatura()).isEqualTo(JANEIRO);
    }

    @Test
    void recusaDataFutura() {
        recusa("A data não pode ser depois de hoje.", () -> criar(1, AMANHA, null));
    }

    @Test
    void recusaCompraComParcelaEmFaturaPaga() {
        cenario.pagarFatura(cartao, FEVEREIRO);

        criar(1, HOJE, null);
        String mensagem =
                "A fatura de 02/2027 já foi paga, e as compras dela não mudam. Para corrigir, lance um estorno.";
        recusa(mensagem, () -> criar(2, HOJE, null));
        assertThat(cenario.compras.listarPorCartao(cartao, cenario.ana)).hasSize(1);
    }

    @Test
    void recusaCategoriaDeReceitaOuArquivada() {
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        arquivar(mercado);

        String deReceita = "A categoria Salário é de receita, e no cartão só entram as de despesa.";
        recusa(deReceita, () -> criarCom(TipoCompra.COMPRA, "-10.00", salario));
        String arquivada = "A categoria Mercado está arquivada. Desarquive-a para usar de novo.";
        recusa(arquivada, () -> criarCom(TipoCompra.COMPRA, "-10.00", mercado));
    }

    @Test
    void estornoUsaCategoriaDeDespesa() {
        UUID estorno = criarCom(TipoCompra.ESTORNO, "50.00", mercado);

        assertThat(guardada(estorno).getCategoriaId()).isEqualTo(mercado);
    }

    @Test
    void cartaoArquivadoSoAceitaTrocarACategoria() {
        UUID compra = criar(1, HOJE, null);
        Cartao arquivado = cenario.cartoes.guardado(cartao).orElseThrow();
        arquivado.arquivar(); // direto no domínio: o caso de uso recusa com fatura por pagar
        cenario.cartoes.salvar(arquivado);
        String mensagem = "O cartão está arquivado.";

        recusa(mensagem, () -> criar(1, HOJE, null));
        recusa(mensagem, () -> editar(compra, 2, HOJE, null));
        recusa(mensagem, () -> excluir.executar(compra));
        assertThat(trocarCategoria.executar(compra, mercado).categoria().id()).isEqualTo(mercado);
    }

    // ---------- editar ----------

    @Test
    void editaTodosOsCampos() {
        UUID compra = criar(1, HOJE, null);
        LocalDate dia7 = LocalDate.of(2026, 12, 7);

        CompraDto editada = editar.executar(compra, reais("-99.90"), 2, dia7, "Livros", mercado, null);

        assertThat(editada.valor()).isEqualByComparingTo("-99.90");
        assertThat(editada.ultimaFatura()).isEqualTo(FEVEREIRO);
        Compra guardada = guardada(compra);
        assertThat(guardada.getData()).isEqualTo(dia7);
        assertThat(guardada.getDescricao()).isEqualTo("Livros");
        assertThat(guardada.getCategoriaId()).isEqualTo(mercado);
        assertThat(guardada.getParcelas()).isEqualTo(2);
    }

    @Test
    void semMesFaturaAEdicaoVoltaParaAFaturaDaData() {
        UUID compra = criar(1, HOJE, FEVEREIRO);

        editar(compra, 1, HOJE, null);

        assertThat(guardada(compra).getPrimeiraFatura()).isEqualTo(JANEIRO);
        assertThat(guardada(compra).isFaturaEscolhida()).isFalse();
    }

    @Test
    void faturaAtualLongeDaDataEAceitaSoSeADataNaoMuda() {
        UUID compra = criar(1, HOJE, FEVEREIRO);
        Compra longe = guardada(compra);
        longe.editar(reais("-10.00"), 1, HOJE, null, null, MARCO, true, HOJE);
        cenario.compras.salvar(longe);

        editar(compra, 2, HOJE, MARCO);

        assertThat(guardada(compra).getPrimeiraFatura()).isEqualTo(MARCO);
        assertThatThrownBy(() -> editar(compra, 2, LocalDate.of(2026, 12, 10), MARCO))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaEdicaoQueSaiDeFaturaPagaOuEntraEmUma() {
        UUID emJaneiro = criar(1, HOJE, null);
        UUID emFevereiro = criar(1, HOJE, FEVEREIRO);
        cenario.pagarFatura(cartao, JANEIRO);

        recusa(JANEIRO_PAGA, () -> editar(emJaneiro, 1, HOJE, FEVEREIRO));
        recusa(JANEIRO_PAGA, () -> editar(emFevereiro, 1, HOJE, JANEIRO));
        assertThat(guardada(emJaneiro).getPrimeiraFatura()).isEqualTo(JANEIRO);
        assertThat(guardada(emFevereiro).getPrimeiraFatura()).isEqualTo(FEVEREIRO);
    }

    @Test
    void recusaAumentarAsParcelasAteUmaFaturaPaga() {
        UUID compra = criar(1, HOJE, null);
        cenario.pagarFatura(cartao, MARCO);

        editar(compra, 2, HOJE, null);
        assertThatThrownBy(() -> editar(compra, 10, HOJE, null)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(guardada(compra).getParcelas()).isEqualTo(2);
    }

    @Test
    void categoriaAtualArquivadaEAceitaAoEditar() {
        UUID compra = criarCom(TipoCompra.COMPRA, "-10.00", mercado);
        arquivar(mercado);

        editar.executar(compra, reais("-20.00"), 1, HOJE, null, mercado, null);

        assertThat(guardada(compra).getCategoriaId()).isEqualTo(mercado);
    }

    // ---------- excluir e trocar categoria ----------

    @Test
    void excluiComTodasAsParcelas() {
        UUID compra = criar(3, HOJE, null);

        excluir.executar(compra);

        assertThat(cenario.compras.guardada(compra)).isEmpty();
    }

    @Test
    void comFaturaPagaSoACategoriaMuda() {
        UUID compra = criar(3, HOJE, null);
        cenario.pagarFatura(cartao, JANEIRO);

        recusa(JANEIRO_PAGA, () -> excluir.executar(compra));
        assertThat(trocarCategoria.executar(compra, mercado).categoria().id()).isEqualTo(mercado);
        assertThat(trocarCategoria.executar(compra, null).categoria()).isNull();
    }

    // ---------- mudar as datas do cartão ----------

    @Test
    void mudarAsDatasMoveSoAsComprasQueOAppColocou() {
        UUID antesDoNovoFechamento = criar(1, LocalDate.of(2026, 12, 8), null);
        UUID depoisDoNovoFechamento = criar(1, HOJE, null);
        UUID escolhida = criar(1, HOJE, JANEIRO);

        mudarDatas(14, 10);

        assertThat(guardada(antesDoNovoFechamento).getPrimeiraFatura()).isEqualTo(JANEIRO);
        assertThat(guardada(depoisDoNovoFechamento).getPrimeiraFatura()).isEqualTo(FEVEREIRO);
        assertThat(guardada(escolhida).getPrimeiraFatura()).isEqualTo(JANEIRO);
    }

    @ParameterizedTest(name = "fecha {0} e vence {1}: de 01/2027 para {2}")
    @CsvSource({"5, 10, 2027-01", "14, 10, 2027-02", "20, 25, 2027-01"})
    void mudarAsDatasRecalculaAFatura(int fecha, int vence, YearMonth esperada) {
        UUID compra = criar(1, HOJE, null);

        mudarDatas(fecha, vence);

        // "20, 25" levaria para 12/2026, antes da primeira fatura: a compra fica onde está
        assertThat(guardada(compra).getPrimeiraFatura()).isEqualTo(esperada);
    }

    @Test
    void mudarAsDatasNaoTiraDeFaturaPagaNemColocaEmUma() {
        UUID paga = criar(1, HOJE, null);
        cenario.pagarFatura(cartao, JANEIRO);
        mudarDatas(14, 10);
        assertThat(guardada(paga).getPrimeiraFatura()).isEqualTo(JANEIRO);

        UUID outroCartao = cenario.cartao("Inter", conta);
        UUID aberta = criarNo(outroCartao);
        cenario.pagarFatura(outroCartao, FEVEREIRO);
        editarCartao.executar(outroCartao, "Inter", regras(14, 10), conta, null);
        assertThat(guardada(aberta).getPrimeiraFatura()).isEqualTo(JANEIRO);
    }

    // ---------- fatura da compra ----------

    @Test
    void sugereAFaturaDaDataESoOfereceAsQueAceitamACompra() {
        FaturaDaCompraDto fatura = faturaDaCompra.executar(cartao, HOJE);

        LocalDate fechamento = LocalDate.of(2027, 1, 5);
        LocalDate vencimento = LocalDate.of(2027, 1, 11);
        assertThat(fatura.sugerida())
                .isEqualTo(new ResumoDaFaturaDto(JANEIRO, fechamento, vencimento, SituacaoFatura.ABERTA));
        assertThat(meses(fatura)).isEqualTo(List.of(JANEIRO, FEVEREIRO));
        assertThat(fatura.opcoes().getLast().situacao()).isEqualTo(SituacaoFatura.FUTURA);
    }

    @Test
    void faturaPagaESugeridaMasNaoEOpcao() {
        cenario.pagarFatura(cartao, JANEIRO);

        FaturaDaCompraDto fatura = faturaDaCompra.executar(cartao, HOJE);

        assertThat(fatura.sugerida().situacao()).isEqualTo(SituacaoFatura.PAGA);
        assertThat(meses(fatura)).isEqualTo(List.of(FEVEREIRO));
        recusa("A data não pode ser depois de hoje.", () -> faturaDaCompra.executar(cartao, AMANHA));
    }

    // ---------- isolamento ----------

    @Test
    void cartaoCompraECategoriaDeOutroUsuarioSao404() {
        UUID compra = criar(1, HOJE, null);
        cenario.entrarComo(cenario.bia);
        UUID categoriaDaBia = cenario.categoria("Mercado", TipoCategoria.DESPESA);

        naoEncontrado(() -> criar(1, HOJE, null));
        naoEncontrado(() -> editar(compra, 1, HOJE, null));
        naoEncontrado(() -> excluir.executar(compra));
        naoEncontrado(() -> trocarCategoria.executar(compra, categoriaDaBia));
        naoEncontrado(() -> faturaDaCompra.executar(cartao, HOJE));
        cenario.entrarComo(cenario.ana);
        naoEncontrado(() -> criarCom(TipoCompra.COMPRA, "-10.00", categoriaDaBia));
        naoEncontrado(() -> trocarCategoria.executar(compra, categoriaDaBia));
    }

    // ---------- auxiliares ----------

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }

    private UUID criar(int parcelas, LocalDate data, YearMonth mesFatura) {
        BigDecimal valor = reais("-100.00");
        CompraDto compra = criar.executar(cartao, TipoCompra.COMPRA, valor, parcelas, data, null, null, mesFatura);
        return compra.id();
    }

    private UUID criarCom(TipoCompra tipo, String valor, UUID categoriaId) {
        CompraDto compra = criar.executar(cartao, tipo, reais(valor), 1, HOJE, null, categoriaId, null);
        return compra.id();
    }

    private UUID criarNo(UUID outroCartao) {
        CompraDto compra = criar.executar(outroCartao, TipoCompra.COMPRA, reais("-1.00"), 1, HOJE, null, null, null);
        return compra.id();
    }

    private void editar(UUID compraId, int parcelas, LocalDate data, YearMonth mesFatura) {
        editar.executar(compraId, reais("-100.00"), parcelas, data, null, null, mesFatura);
    }

    private void mudarDatas(int fecha, int vence) {
        editarCartao.executar(cartao, "Nubank", regras(fecha, vence), conta, null);
    }

    private static RegrasDoCartao regras(int fecha, int vence) {
        return new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
    }

    private void arquivar(UUID categoriaId) {
        ArquivarCategoriaUseCase arquivar =
                new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);
        arquivar.executar(categoriaId);
    }

    private Compra guardada(UUID id) {
        return cenario.compras.guardada(id).orElseThrow();
    }

    private static List<YearMonth> meses(FaturaDaCompraDto fatura) {
        return fatura.opcoes().stream().map(ResumoDaFaturaDto::mesReferencia).toList();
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
