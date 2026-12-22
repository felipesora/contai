package br.com.contai.api.fatura;

import static br.com.contai.api.support.ApiFinanceira.ler;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.ContasNoPassado;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Faturas com o filtro de segurança real (issue #176, ADR 0027). O relógio é o real: cada teste parte da última fatura
 * fechada, com uma compra de 300,00. As regras que dependem de um dia certo ficam no teste dos casos de uso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class FaturasIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    @Autowired
    Calendario calendario;

    @Autowired
    JdbcTemplate jdbc;

    ApiFinanceira api;
    SessoesDeTeste sessoes;
    UsuarioLogado usuario;
    UUID conta;
    UUID cartao;
    LocalDate hoje;
    YearMonth fechada;

    @BeforeEach
    void cartaoComFaturaFechada() {
        sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
        conta = api.conta(usuario, "1000.00");
        new ContasNoPassado(jdbc).informadaEm(conta, hoje.minusDays(60));
        cartao = api.cartao(usuario, "Nubank", conta);
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        fechada = CicloDoCartao.semAjustes(regras).faturaDe(hoje).minusMonths(1);
        UUID compra = api.compra(usuario, cartao, 1, hoje);
        // A API não deixa lançar antes da primeira fatura de um cartão novo
        LocalDate mes = fechada.atDay(1);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", mes, cartao);
        String mover = "UPDATE compra SET primeira_fatura = ?, ultima_fatura = ?, fatura_escolhida = true WHERE id = ?";
        jdbc.update(mover, mes, mes, compra);
    }

    private MvcTestResult pagar() {
        return api.pagarFatura(usuario, cartao, fechada, hoje, conta, "-300.00");
    }

    private static void regraDeNegocio(MvcTestResult resultado, String trecho) {
        assertThat(resultado).hasStatus(422);
        assertThat(ler(resultado, "$.mensagem")).contains(trecho);
    }

    // ---------- pagar e desfazer ----------

    @Test
    void pagarBaixaOSaldoEExcluirOPagamentoReabreAFatura() {
        MvcTestResult pago = pagar();

        assertThat(pago).hasStatus(201);
        assertThat(ler(pago, "$.tipo")).isEqualTo("PAGAMENTO_FATURA");
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("700.00");
        MvcTestResult paga = api.fatura(usuario, cartao, fechada);
        assertThat(ler(paga, "$.situacao")).isEqualTo("PAGA");
        assertThat(ler(paga, "$.pagamento.data")).isEqualTo(hoje.toString());
        assertThat(ler(paga, "$.pagamento.conta.id")).isEqualTo(conta.toString());
        regraDeNegocio(pagar(), "já foi paga");

        UUID lancamento = UUID.fromString(ler(pago, "$.id"));
        assertThat(api.excluirLancamento(usuario, lancamento)).hasStatus(204);

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("1000.00");
        var reaberta = assertThat(api.fatura(usuario, cartao, fechada)).bodyJson();
        reaberta.extractingPath("$.pagamento").isNull();
        assertThat(pagar()).hasStatus(201);
    }

    @Test
    void parceladaSaiDaListaAoPagarAUltimaEVoltaSeOPagamentoForExcluido() {
        // 300,00 em 2x, com a última parcela na fatura fechada; a anterior já foi paga
        YearMonth anterior = fechada.minusMonths(1);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", anterior.atDay(1), cartao);
        jdbc.update(
                "UPDATE compra SET parcelas = 2, primeira_fatura = ? WHERE cartao_id = ?", anterior.atDay(1), cartao);
        assertThat(api.pagarFatura(usuario, cartao, anterior, hoje, conta, "-150.00"))
                .hasStatus(201);

        MvcTestResult antes = api.parceladas(usuario, cartao);
        assertThat(antes).hasStatusOk();
        assertThat(ler(antes, "$.totalRestante")).isEqualTo("-150.00");
        assertThat(ler(antes, "$.compras[0].valorDaCompra")).isEqualTo("-300.00");
        assertThat(ler(antes, "$.compras[0].valorRestante")).isEqualTo("-150.00");
        assertThat(ler(antes, "$.compras[0].proximaFatura")).isEqualTo(fechada.toString());
        assertThat(ler(antes, "$.compras[0].ultimaFatura")).isEqualTo(fechada.toString());

        MvcTestResult pago = api.pagarFatura(usuario, cartao, fechada, hoje, conta, "-150.00");
        assertThat(pago).hasStatus(201);
        MvcTestResult quitada = api.parceladas(usuario, cartao);
        assertThat(ler(quitada, "$.totalRestante")).isEqualTo("0.00");
        assertThat(quitada).bodyJson().extractingPath("$.compras").asArray().isEmpty();

        assertThat(api.excluirLancamento(usuario, UUID.fromString(ler(pago, "$.id"))))
                .hasStatus(204);
        assertThat(ler(api.parceladas(usuario, cartao), "$.totalRestante")).isEqualTo("-150.00");
    }

    @Test
    void creditoDaFaturaAnteriorAbateOPagamentoESaiDosTotaisPorCategoria() {
        YearMonth anterior = fechada.minusMonths(1);
        UUID estorno = estornoEm(anterior, "100.00");

        MvcTestResult abatida = api.fatura(usuario, cartao, fechada);
        assertThat(ler(abatida, "$.creditoAnterior")).isEqualTo("100.00");
        assertThat(ler(abatida, "$.total")).isEqualTo("-200.00");
        regraDeNegocio(pagar(), "O total da fatura mudou");
        MvcTestResult pago = api.pagarFatura(usuario, cartao, fechada, hoje, conta, "-200.00");
        assertThat(pago).hasStatus(201);

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("800.00");
        assertThat(ler(api.fatura(usuario, cartao, anterior), "$.quitadaNaFatura"))
                .isEqualTo(fechada.toString());
        assertThat(ler(api.listarFaturas(usuario, cartao), "$[0].quitadaNaFatura"))
                .isEqualTo(fechada.toString());
        assertThat(ler(api.totaisDoMes(usuario, YearMonth.from(hoje)), "$[0].total"))
                .isEqualTo("-200.00");
        regraDeNegocio(api.excluirCompra(usuario, estorno), "já foi usado");

        assertThat(api.excluirLancamento(usuario, UUID.fromString(ler(pago, "$.id"))))
                .hasStatus(204);
        assertThat(ler(api.fatura(usuario, cartao, fechada), "$.total")).isEqualTo("-200.00");
        assertThat(api.excluirCompra(usuario, estorno)).hasStatus(204);
    }

    @Test
    void faturaCobertaPeloCreditoNaoTemOQuePagar() {
        estornoEm(fechada.minusMonths(1), "400.00");

        MvcTestResult coberta = api.fatura(usuario, cartao, fechada);
        assertThat(ler(coberta, "$.situacao")).isEqualTo("SEM_COBRANCA");
        assertThat(ler(coberta, "$.total")).isEqualTo("100.00");
        var corpo = assertThat(coberta).bodyJson();
        corpo.extractingPath("$.quitadaNaFatura").isNull();
        regraDeNegocio(api.pagarFatura(usuario, cartao, fechada, hoje, conta, "100.00"), "não tem nada a pagar");
    }

    @Test
    void mesMuitoDistanteRespondeSemPercorrerTodosOsMeses() {
        assertThat(api.fatura(usuario, cartao, YearMonth.of(9999, 12))).hasStatusOk();
    }

    /** Direto no banco: a API não deixa lançar antes da primeira fatura, que passa a ser a do mês. */
    private UUID estornoEm(YearMonth mes, String valor) {
        UUID id = api.compra(usuario, cartao, 1, hoje);
        LocalDate dia = mes.atDay(1);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", dia, cartao);
        String mudar = "UPDATE compra SET tipo = 'ESTORNO', valor = ?, primeira_fatura = ?, ultima_fatura = ?,"
                + " fatura_escolhida = true WHERE id = ?";
        jdbc.update(mudar, new BigDecimal(valor), dia, dia, id);
        return id;
    }

    @Test
    void pagamentoApareceNoExtratoENosLancamentosDoMes() {
        assertThat(pagar()).hasStatus(201);

        YearMonth mes = YearMonth.from(hoje);
        String caminho = "$[?(@.tipo == 'PAGAMENTO_FATURA')].descricao";
        String descricao = "Pagamento da fatura Nubank";
        var extrato = assertThat(api.listarLancamentos(usuario, conta, mes)).bodyJson();
        extrato.extractingPath(caminho).asArray().containsExactly(descricao);
        var doMes = assertThat(api.lancamentosDoMes(usuario, mes)).bodyJson();
        doMes.extractingPath(caminho).asArray().containsExactly(descricao);
    }

    @Test
    void pagamentoNaoPodeSerEditadoNemGanharCategoria() {
        UUID lancamento = UUID.fromString(ler(pagar(), "$.id"));
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");

        regraDeNegocio(api.editarLancamento(usuario, lancamento, "-1.00", hoje), "não é editado");
        regraDeNegocio(api.trocarCategoria(usuario, lancamento, mercado), "não tem categoria");
        MvcTestResult direto = api.criarLancamento(usuario, conta, "PAGAMENTO_FATURA", "-1.00", hoje, "Direto");
        regraDeNegocio(direto, "Só receita ou despesa");
    }

    @Test
    void pagamentoNoDiaDoSaldoInformadoSegueAResposta() {
        UUID inter = api.conta(usuario, "500.00");

        MvcTestResult pago = api.pagarFatura(usuario, cartao, fechada, hoje, inter, "-300.00", true);

        assertThat(pago).hasStatus(201);
        assertThat(api.saldoAtual(usuario, inter)).isEqualTo("500.00");
        UUID lancamento = UUID.fromString(ler(pago, "$.id"));
        assertThat(api.excluirLancamento(usuario, lancamento)).hasStatus(204);
        MvcTestResult denovo = api.pagarFatura(usuario, cartao, fechada, hoje, inter, "-300.00");
        assertThat(denovo).hasStatus(201);
        assertThat(api.saldoAtual(usuario, inter)).isEqualTo("200.00");
    }

    @Test
    void doisPagamentosAoMesmoTempoCriamUmLancamentoSo() throws Exception {
        CompletableFuture<MvcTestResult> primeiro = CompletableFuture.supplyAsync(this::pagar);
        CompletableFuture<MvcTestResult> segundo = CompletableFuture.supplyAsync(this::pagar);

        int soma = status(primeiro) + status(segundo);

        assertThat(soma).isEqualTo(201 + 422);
        String sql = "SELECT count(*) FROM lancamento WHERE conta_id = ? AND tipo = 'PAGAMENTO_FATURA'";
        assertThat(jdbc.queryForObject(sql, Integer.class, conta)).isEqualTo(1);
    }

    private static int status(CompletableFuture<MvcTestResult> chamada) throws Exception {
        return chamada.get(10, TimeUnit.SECONDS).getResponse().getStatus();
    }

    @Test
    void semTotalOuComMesMalFormatadoE400() {
        assertThat(api.pagarFatura(usuario, cartao, fechada, hoje, conta, "")).hasStatus(400);
        MvcTestResult mesErrado = mvc.get()
                .uri("/api/cartoes/{id}/faturas/janeiro", cartao)
                .cookie(usuario.sessao().access())
                .exchange();
        assertThat(mesErrado).hasStatus(400);
    }

    // ---------- ver e ajustar ----------

    @Test
    void faturaTrazOsItensComOQueAEdicaoPrecisa() {
        MvcTestResult fatura = api.fatura(usuario, cartao, fechada);

        var json = assertThat(fatura).hasStatusOk().bodyJson();

        json.extractingPath("$.cartaoId").isEqualTo(cartao.toString());
        json.extractingPath("$.total").isEqualTo("-300.00");
        json.extractingPath("$.fechamentoAjustado").isEqualTo(false);
        json.extractingPath("$.itens[0].descricao").isEqualTo("Tênis");
        json.extractingPath("$.itens[0].parcela").isEqualTo(1);
        json.extractingPath("$.itens[0].valor").isEqualTo("-300.00");
        json.extractingPath("$.itens[0].valorDaCompra").isEqualTo("-300.00");
        json.extractingPath("$.itens[0].categoria").isNull();
        json.extractingPath("$.itens[0].primeiraFatura").isEqualTo(fechada.toString());
        json.extractingPath("$.itens[0].faturaEscolhida").isEqualTo(true);
        assertThat(api.fatura(usuario, cartao, fechada.minusMonths(1))).hasStatus(404);
    }

    @Test
    void listaDeFaturasVaiAteAAberta() {
        var json = assertThat(api.listarFaturas(usuario, cartao)).hasStatusOk().bodyJson();

        String aberta = fechada.plusMonths(1).toString();
        json.extractingPath("$[*].mesReferencia").asArray().containsExactly(fechada.toString(), aberta);
        json.extractingPath("$[0].total").isEqualTo("-300.00");
        json.extractingPath("$[1].situacao").isEqualTo("ABERTA");
    }

    @Test
    void ajusteFicaGravadoMesmoDepoisDePagarEDesfazer() {
        LocalDate fechamento = LocalDate.parse(ler(api.fatura(usuario, cartao, fechada), "$.fechamento"));
        LocalDate umDiaAntes = fechamento.minusDays(1);

        MvcTestResult ajustada = api.ajustarFechamento(usuario, cartao, fechada, umDiaAntes);

        assertThat(ajustada).hasStatusOk();
        assertThat(ler(ajustada, "$.fechamento")).isEqualTo(umDiaAntes.toString());
        UUID lancamento = UUID.fromString(ler(pagar(), "$.id"));
        regraDeNegocio(api.ajustarFechamento(usuario, cartao, fechada, null), "já foi paga");
        assertThat(api.excluirLancamento(usuario, lancamento)).hasStatus(204);
        MvcTestResult reaberta = api.fatura(usuario, cartao, fechada);
        assertThat(ler(reaberta, "$.fechamento")).isEqualTo(umDiaAntes.toString());
        assertThat(api.ajustarFechamento(usuario, cartao, fechada, null)).hasStatusOk();
        assertThat(ler(api.fatura(usuario, cartao, fechada), "$.fechamento")).isEqualTo(fechamento.toString());
    }

    // ---------- lista de cartões ----------

    @Test
    void cartaoMostraAFaturaAPagarENaoPodeSerArquivado() {
        jdbc.update("UPDATE cartao SET limite = 1000 WHERE id = ?", cartao);

        var json = assertThat(api.listarCartoes(usuario)).hasStatusOk().bodyJson();

        json.extractingPath("$[0].faturaAtual.mesReferencia")
                .isEqualTo(fechada.plusMonths(1).toString());
        json.extractingPath("$[0].aPagar[0].mesReferencia").isEqualTo(fechada.toString());
        json.extractingPath("$[0].aPagar[0].total").isEqualTo("-300.00");
        json.extractingPath("$[0].limiteDisponivel").isEqualTo("700.00");
        regraDeNegocio(api.arquivarCartao(usuario, cartao), "faturas por pagar");
        assertThat(pagar()).hasStatus(201);
        assertThat(api.arquivarCartao(usuario, cartao)).hasStatus(204);
    }

    // ---------- totais por categoria ----------

    @Test
    void totaisPorCategoriaFechamComOQueSaiuDasContas() {
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");
        jdbc.update("UPDATE compra SET categoria_id = ? WHERE cartao_id = ?", mercado, cartao);
        UUID outroCartao = api.cartao(usuario, "Inter", conta);
        jdbc.update("""
                INSERT INTO compra (user_id, cartao_id, tipo, valor, parcelas, data, primeira_fatura, ultima_fatura)
                SELECT user_id, id, 'COMPRA', -100, 3, CURRENT_DATE, ?, ? FROM cartao WHERE id = ?
                """, fechada.atDay(1), fechada.plusMonths(2).atDay(1), outroCartao);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", fechada.atDay(1), outroCartao);
        UUID reserva = api.contaDeInvestimento(usuario, "Reserva", "0.00");
        api.transferencia(usuario, conta, reserva, "50.00", hoje);
        api.lancamento(usuario, conta, "DESPESA", "-20.00", hoje, mercado);
        YearMonth mes = YearMonth.from(hoje);

        UUID pagamento = UUID.fromString(ler(pagar(), "$.id"));
        MvcTestResult outra = api.pagarFatura(usuario, outroCartao, fechada, hoje, conta, "-33.34");
        assertThat(outra).hasStatus(201);

        MvcTestResult totais = api.totaisDoMes(usuario, mes);
        assertThat(ler(totais, "$[0].categoria.nome")).isEqualTo("Mercado");
        assertThat(ler(totais, "$[0].total")).isEqualTo("-320.00");
        assertThat(ler(totais, "$[1].total")).isEqualTo("-33.34");
        String tipos = "('DESPESA', 'PAGAMENTO_FATURA')";
        String sql = "SELECT sum(valor)::text FROM lancamento WHERE conta_id = ? AND tipo IN " + tipos;
        assertThat(jdbc.queryForObject(sql, String.class, conta)).isEqualTo("-353.34");

        assertThat(api.excluirLancamento(usuario, pagamento)).hasStatus(204);
        assertThat(ler(api.totaisDoMes(usuario, mes), "$[0].total")).isEqualTo("-20.00");
    }

    @Test
    void comprasPagasTrazemAFaturaEAConta() {
        YearMonth mes = YearMonth.from(hoje);
        var antes = assertThat(api.comprasPagas(usuario, mes)).hasStatusOk().bodyJson();
        antes.extractingPath("$[*].compraId").asArray().isEmpty();
        assertThat(pagar()).hasStatus(201);

        var json = assertThat(api.comprasPagas(usuario, mes)).hasStatusOk().bodyJson();

        json.extractingPath("$[0].cartao.nome").isEqualTo("Nubank");
        json.extractingPath("$[0].mesFatura").isEqualTo(fechada.toString());
        json.extractingPath("$[0].tipo").isEqualTo("COMPRA");
        json.extractingPath("$[0].dataPagamento").isEqualTo(hoje.toString());
        json.extractingPath("$[0].parcelas").isEqualTo(1);
        json.extractingPath("$[0].valor").isEqualTo("-300.00");
        json.extractingPath("$[0].conta.id").isEqualTo(conta.toString());
        json.extractingPath("$[0].categoria").isNull();
        String caminho = "$[?(@.cartao.id == '%s')]".formatted(cartao);
        var doOutro = assertThat(api.comprasPagas(sessoes.usuarioB(), mes)).bodyJson();
        doOutro.extractingPath(caminho).asArray().isEmpty();
    }

    // ---------- isolamento ----------

    @Test
    void faturaCartaoEContaDeOutroUsuarioSao404() {
        UsuarioLogado outro = sessoes.usuarioB();
        UUID contaDoOutro = api.conta(outro, "1000.00");

        naoEncontrado(api.listarFaturas(outro, cartao));
        naoEncontrado(api.fatura(outro, cartao, fechada));
        naoEncontrado(api.ajustarFechamento(outro, cartao, fechada, null));
        naoEncontrado(api.pagarFatura(outro, cartao, fechada, hoje, contaDoOutro, "-300.00"));
        naoEncontrado(api.pagarFatura(usuario, cartao, fechada, hoje, contaDoOutro, "-300.00"));
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }
}
