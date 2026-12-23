package br.com.contai.application.cartao.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.cartao.dto.ParcelaEmAndamento;
import br.com.contai.application.cartao.dto.ResumoDaFaturaDto;
import br.com.contai.application.cartao.dto.ValorInicial;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.CompraDeTeste;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Hoje é 14/12/2026 no cenário. */
class CartaoUseCasesTest {

    private static final RegrasDoCartao FECHA_5_VENCE_10 = regras(5, 10);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "100.00");

    private final CriarCartaoUseCase criar = new CriarCartaoUseCase(
            cenario.contasDoUsuario, cenario.cartoes, cenario.compras, cenario.calendario, cenario.clock);
    private final EditarCartaoUseCase editar = new EditarCartaoUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.contasDoUsuario,
            cenario.cartoes,
            cenario.compras,
            cenario.faturas,
            cenario.calendario);
    private final ArquivarCartaoUseCase arquivar = new ArquivarCartaoUseCase(
            cenario.cartoesDoUsuario, cenario.comprasDoUsuario, cenario.cartoes, cenario.compras, cenario.calendario);
    private final DesarquivarCartaoUseCase desarquivar =
            new DesarquivarCartaoUseCase(cenario.cartoesDoUsuario, cenario.cartoes);
    private final ExcluirCartaoUseCase excluir =
            new ExcluirCartaoUseCase(cenario.cartoesDoUsuario, cenario.cartoes, cenario.compras, cenario.recorrencias);
    private final ListarCartoesUseCase listar = new ListarCartoesUseCase(
            cenario.cartoes,
            cenario.contas,
            cenario.compras,
            cenario.faturas,
            cenario.usuarioLogado,
            cenario.calendario);
    private final FaturasEmAbertoUseCase faturasEmAberto = new FaturasEmAbertoUseCase(cenario.calendario);

    // ---------- criar ----------

    @Test
    void criaOCartaoDoUsuarioLogado() {
        CartaoDto criado = criar("  Nubank  ", FECHA_5_VENCE_10, conta, new BigDecimal("5000"));

        assertThat(criado.nome()).isEqualTo("Nubank");
        assertThat(criado.arquivado()).isFalse();
        assertThat(criado.fechamento()).isEqualTo(RegraDeData.diaFixo(5));
        assertThat(criado.vencimento()).isEqualTo(RegraDeData.diaFixo(10));
        assertThat(criado.conta()).isEqualTo(new CartaoDto.Conta(conta, "Nubank conta", false));
        assertThat(criado.limite()).isEqualTo(new BigDecimal("5000.00"));
        assertThat(guardado(criado.id()).getUserId()).isEqualTo(cenario.ana);
    }

    @Test
    void limiteEOpcional() {
        CartaoDto criado = criar("Nubank", FECHA_5_VENCE_10, conta, null);

        assertThat(criado.limite()).isNull();
    }

    @ParameterizedTest(name = "fecha {0} e vence {1}: {2}")
    @CsvSource({"10, 17, 2026-12", "5, 10, 2027-01", "28, 5, 2027-01", "14, 20, 2026-12", "15, 20, 2026-12"})
    void primeiraFaturaEAFechadaQueAindaNaoVenceuOuAAberta(int fecha, int vence, YearMonth primeira) {
        UUID id = criar("Nubank", regras(fecha, vence), conta, null).id();

        assertThat(guardado(id).getPrimeiraFatura()).isEqualTo(primeira);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-1.00"})
    void recusaLimiteZeroOuNegativo(BigDecimal limite) {
        recusa("O limite deve ser maior que zero.", () -> criar("Nubank", FECHA_5_VENCE_10, conta, limite));
    }

    @Test
    void recusaNomeVazioOuLongo() {
        String longo = "a".repeat(101);

        recusa("Informe o nome do cartão.", () -> criar("  ", FECHA_5_VENCE_10, conta, null));
        recusa("Use no máximo 100 caracteres.", () -> criar(longo, FECHA_5_VENCE_10, conta, null));
    }

    @Test
    void recusaContaDeInvestimento() {
        UUID reserva = cenario.contaDeInvestimento("Reserva", "100.00");

        String mensagem = "Uma conta de investimento não pode pagar a fatura.";
        recusa(mensagem, () -> criar("Nubank", FECHA_5_VENCE_10, reserva, null));
    }

    @Test
    void recusaContaArquivada() {
        arquivarConta();

        String mensagem = "A conta Nubank conta está arquivada. Desarquive-a para usar de novo.";
        recusa(mensagem, () -> criar("Nubank", FECHA_5_VENCE_10, conta, null));
    }

    // ---------- cartão já em uso ----------

    @Test
    void valoresIniciaisEParcelasEmAndamentoViramCompras() {
        ValorInicial fechada = new ValorInicial(DEZEMBRO, new BigDecimal("-850.00"));
        ValorInicial aberta = new ValorInicial(JANEIRO, new BigDecimal("-120.50"));
        ParcelaEmAndamento celular = new ParcelaEmAndamento("Celular", new BigDecimal("-100.00"), 4);

        UUID id = criarEmUso(List.of(fechada, aberta), List.of(celular));

        List<Compra> compras = cenario.compras.listarPorCartao(id, cenario.ana);
        assertThat(compras).hasSize(3);
        confere(compras.get(0), "Valor inicial da fatura", "-850.00", 1, DEZEMBRO);
        confere(compras.get(1), "Valor inicial da fatura", "-120.50", 1, JANEIRO);
        confere(compras.get(2), "Celular", "-400.00", 4, YearMonth.of(2027, 2));
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    private void confere(Compra compra, String descricao, String valor, int parcelas, YearMonth fatura) {
        assertThat(compra.getDescricao()).isEqualTo(descricao);
        assertThat(compra.getValor()).isEqualByComparingTo(valor);
        assertThat(compra.getParcelas()).isEqualTo(parcelas);
        assertThat(compra.getPrimeiraFatura()).isEqualTo(fatura);
        assertThat(compra.getData()).isEqualTo(CenarioContas.HOJE);
        assertThat(compra.getCategoriaId()).isNull();
        assertThat(compra.isFaturaEscolhida()).isTrue();
    }

    @Test
    void recusaValorInicialDeOutraFaturaOuRepetido() {
        ValorInicial longe = new ValorInicial(YearMonth.of(2027, 2), new BigDecimal("-10.00"));
        ValorInicial janeiro = new ValorInicial(JANEIRO, new BigDecimal("-10.00"));

        String foraDasAbertas = "O valor inicial só vale para as faturas em aberto do cartão.";
        recusa(foraDasAbertas, () -> criarEmUso(List.of(longe), List.of()));
        String repetido = "Informe um só valor inicial para cada fatura.";
        recusa(repetido, () -> criarEmUso(List.of(janeiro, janeiro), List.of()));
        assertThat(ids(false)).isEmpty();
    }

    @Test
    void parcelaEmAndamentoInvalidaNaoCriaOCartao() {
        ParcelaEmAndamento nenhuma = new ParcelaEmAndamento("Celular", new BigDecimal("-100.00"), 0);
        ParcelaEmAndamento positiva = new ParcelaEmAndamento("Celular", new BigDecimal("100.00"), 4);

        recusa("Informe quantas parcelas faltam.", () -> criarEmUso(List.of(), List.of(nenhuma)));
        String sinal = "Valor inválido: compra é negativa, estorno é positivo e nenhum dos dois é zero.";
        recusa(sinal, () -> criarEmUso(List.of(), List.of(positiva)));
        assertThat(ids(false)).isEmpty();
    }

    // ---------- editar ----------

    @Test
    void editaTudoMenosAPrimeiraFatura() {
        UUID id = cenario.cartao("Nubank", conta);
        UUID inter = cenario.conta("Inter", "10.00");

        CartaoDto editado = editar.executar(id, "Roxinho", regras(10, 17), inter, BigDecimal.TEN);

        assertThat(editado.nome()).isEqualTo("Roxinho");
        assertThat(editado.conta().id()).isEqualTo(inter);
        Cartao guardado = guardado(id);
        assertThat(guardado.getNome()).isEqualTo("Roxinho");
        assertThat(guardado.getRegras()).isEqualTo(regras(10, 17));
        assertThat(guardado.getContaId()).isEqualTo(inter);
        assertThat(guardado.getLimite()).isEqualByComparingTo("10.00");
        assertThat(guardado.getPrimeiraFatura()).isEqualTo(JANEIRO);
    }

    @Test
    void editarAceitaAContaAtualArquivadaENaoOutra() {
        UUID id = cenario.cartao("Nubank", conta);
        UUID outroCartao = cenario.cartao("Inter", cenario.conta("Inter", "10.00"));
        arquivarConta();

        CartaoDto editado = editar.executar(id, "Roxinho", FECHA_5_VENCE_10, conta, null);

        assertThat(editado.nome()).isEqualTo("Roxinho");
        String mensagem = "A conta Nubank conta está arquivada. Desarquive-a para usar de novo.";
        recusa(mensagem, () -> editar.executar(outroCartao, "Inter", FECHA_5_VENCE_10, conta, null));
    }

    @Test
    void edicaoInvalidaNaoMudaNada() {
        UUID id = cenario.cartao("Nubank", conta);

        String mensagem = "O limite deve ser maior que zero.";
        recusa(mensagem, () -> editar.executar(id, "Roxinho", regras(10, 17), conta, BigDecimal.ZERO));

        assertThat(guardado(id).getNome()).isEqualTo("Nubank");
    }

    // ---------- arquivar, desarquivar e listar ----------

    @Test
    void arquivadoSaiDaListaEVoltaAoDesarquivar() {
        UUID nubank = cenario.cartao("Nubank", conta);
        UUID inter = cenario.cartao("Inter", conta);
        assertThat(ids(false)).isEqualTo(List.of(inter, nubank));

        arquivar.executar(inter);
        assertThat(ids(false)).isEqualTo(List.of(nubank));
        assertThat(ids(true)).isEqualTo(List.of(inter));

        desarquivar.executar(inter);
        assertThat(ids(false)).isEqualTo(List.of(inter, nubank));
    }

    @Test
    void arquivadoNaoEEditadoNemArquivadoDeNovo() {
        UUID id = cenario.cartao("Nubank", conta);
        recusa("O cartão já está ativo.", () -> desarquivar.executar(id));
        arquivar.executar(id);

        recusa("O cartão está arquivado.", () -> arquivar.executar(id));
        recusa("O cartão está arquivado.", () -> editar.executar(id, "Roxinho", FECHA_5_VENCE_10, conta, null));
        recusa("O cartão está arquivado.", () -> cenario.cartoesDoUsuario.buscarAtivo(id));
    }

    @Test
    void listaMostraAContaMesmoArquivada() {
        cenario.cartao("Nubank", conta);
        arquivarConta();

        CartaoDto.Conta listada = listar.executar(false).getFirst().conta();

        assertThat(listada).isEqualTo(new CartaoDto.Conta(conta, "Nubank conta", true));
    }

    // ---------- excluir ----------

    @Test
    void excluiCartaoSemUso() {
        UUID id = cenario.cartao("Nubank", conta);

        excluir.executar(id);

        assertThat(cenario.cartoes.guardado(id)).isEmpty();
    }

    @Test
    void naoExcluiCartaoComCompras() {
        UUID id = cenario.cartao("Nubank", conta);
        Cartao cartao = guardado(id);
        BigDecimal valor = new BigDecimal("-10.00");
        cenario.compras.salvar(CompraDeTeste.criar(cartao, TipoCompra.COMPRA, valor, 1, CenarioContas.HOJE, JANEIRO));

        String mensagem = "O cartão tem compras e não pode ser excluído: arquive o cartão.";
        recusa(mensagem, () -> excluir.executar(id));
        assertThat(cenario.cartoes.guardado(id)).isPresent();
    }

    @Test
    void naoExcluiCartaoUsadoPorRecorrencia() {
        UUID id = cenario.cartao("Nubank", conta);
        cenario.recorrencias.salvar(Recorrencia.criar(
                cenario.ana,
                "Netflix",
                TipoMovimento.DESPESA,
                new BigDecimal("-40.00"),
                null,
                guardado(id),
                null,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(15),
                JANEIRO,
                null,
                DEZEMBRO,
                cenario.clock));

        String mensagem = "O cartão é usado por uma recorrência e não pode ser excluído: arquive o cartão.";
        recusa(mensagem, () -> excluir.executar(id));
        assertThat(cenario.cartoes.guardado(id)).isPresent();
    }

    // ---------- isolamento ----------

    @Test
    void cartaoEContaDeOutroUsuarioSao404() {
        UUID daAna = cenario.cartao("Nubank", conta);
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        UUID daBia = cenario.cartao("Inter", contaDaBia);

        naoEncontrado(() -> editar.executar(daAna, "Meu", FECHA_5_VENCE_10, contaDaBia, null));
        naoEncontrado(() -> arquivar.executar(daAna));
        naoEncontrado(() -> desarquivar.executar(daAna));
        naoEncontrado(() -> excluir.executar(daAna));
        naoEncontrado(() -> criar("Meu", FECHA_5_VENCE_10, conta, null));
        naoEncontrado(() -> editar.executar(daBia, "Meu", FECHA_5_VENCE_10, conta, null));
        assertThat(ids(false)).isEqualTo(List.of(daBia));
    }

    // ---------- faturas em aberto ----------

    @Test
    void faturasEmAbertoTrazemAFechadaQueAindaNaoVenceu() {
        LocalDate dia10 = LocalDate.of(2026, 12, 10);
        LocalDate dia17 = LocalDate.of(2026, 12, 17);
        LocalDate dia11 = LocalDate.of(2027, 1, 11);
        LocalDate dia18 = LocalDate.of(2027, 1, 18);
        ResumoDaFaturaDto fechada = new ResumoDaFaturaDto(DEZEMBRO, dia10, dia17, SituacaoFatura.FECHADA);
        ResumoDaFaturaDto aberta = new ResumoDaFaturaDto(JANEIRO, dia11, dia18, SituacaoFatura.ABERTA);

        assertThat(faturasEmAberto.executar(regras(10, 17))).isEqualTo(List.of(fechada, aberta));
    }

    @Test
    void faturasEmAbertoTrazemSoAAbertaQuandoAAnteriorVenceu() {
        List<ResumoDaFaturaDto> faturas = faturasEmAberto.executar(FECHA_5_VENCE_10);

        assertThat(faturas).hasSize(1);
        assertThat(faturas.getFirst().mesReferencia()).isEqualTo(JANEIRO);
        assertThat(faturas.getFirst().situacao()).isEqualTo(SituacaoFatura.ABERTA);
    }

    // ---------- auxiliares ----------

    private CartaoDto criar(String nome, RegrasDoCartao regras, UUID contaId, BigDecimal limite) {
        return criar.executar(nome, regras, contaId, limite, List.of(), List.of(), List.of());
    }

    /** Fecha 10 e vence 17: em 14/12, as faturas de 12/2026 e de 01/2027 estão em aberto. */
    private UUID criarEmUso(List<ValorInicial> valores, List<ParcelaEmAndamento> parcelas) {
        CartaoDto criado = criar.executar("Nubank", regras(10, 17), conta, null, valores, List.of(), parcelas);
        return criado.id();
    }

    private static RegrasDoCartao regras(int fecha, int vence) {
        return new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
    }

    private Cartao guardado(UUID id) {
        return cenario.cartoes.guardado(id).orElseThrow();
    }

    private List<UUID> ids(boolean arquivados) {
        return listar.executar(arquivados).stream().map(CartaoDto::id).toList();
    }

    private void arquivarConta() {
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(conta);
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
