package br.com.contai.api.investimento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.IllegalTransactionStateException;

/** As escritas de {@code /api/investimentos}, com o banco de verdade: transação desfeita, trava e isolamento. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class InvestimentoEscritaIntegracaoTest {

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

    @Autowired
    ContaRepository contaRepository;

    ApiFinanceira api;
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate hoje;
    UUID nubank;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        nubank = api.conta(a, "10000.00");
    }

    // ---------- atalhos ----------

    private MvcTestResult post(UsuarioLogado quem, String caminho, String json) {
        return api.escreverInvestimento(quem, HttpMethod.POST, caminho, json);
    }

    private MvcTestResult put(UsuarioLogado quem, String caminho, String json) {
        return api.escreverInvestimento(quem, HttpMethod.PUT, caminho, json);
    }

    private MvcTestResult delete(UsuarioLogado quem, String caminho) {
        return api.escreverInvestimento(quem, HttpMethod.DELETE, caminho, null);
    }

    private static String valor(String valor, LocalDate data) {
        return """
                {"valor":"%s","data":"%s"}""".formatted(valor, data);
    }

    private static String movimento(UUID contaId, String valor, LocalDate data, boolean total) {
        return """
                {"contaId":"%s","valor":"%s","data":"%s","descricao":"Reserva","total":%s}""".formatted(contaId, valor, data, total);
    }

    private static String jaAplicado(String aplicado) {
        return """
                {"nome":"CDB 2028","tipo":"CDB","instituicao":"Nubank","jaAplicado":{"aplicado":"%s"}}""".formatted(aplicado);
    }

    private static String comAplicacao(UUID contaId, String valor, LocalDate data) {
        return """
                {"nome":"CDB 2028","tipo":"CDB","instituicao":null,
                 "aplicacao":{"contaId":"%s","valor":"%s","data":"%s","incluidoNoSaldoDaConta":false}}""".formatted(contaId, valor, data);
    }

    private static String edicao(String nome, String aplicadoInicial) {
        return """
                {"nome":"%s","tipo":"LCI","instituicao":"Inter","aplicadoInicial":"%s"}""".formatted(nome, aplicadoInicial);
    }

    private static String ler(MvcTestResult resultado, String caminho) {
        return JsonPath.read(
                        new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), caminho)
                .toString();
    }

    private UUID produto(UsuarioLogado quem, String aplicado) {
        MvcTestResult criado = post(quem, "", jaAplicado(aplicado));
        assertThat(criado).hasStatus(201);
        return UUID.fromString(ler(criado, "$.id"));
    }

    private static void campo(MvcTestResult resultado, String caminho, Object esperado) {
        assertThat(resultado).bodyJson().extractingPath(caminho).isEqualTo(esperado);
    }

    private static void numeros(MvcTestResult r, String aplicado, String resgatado, String atual, String rendimento) {
        assertThat(r).hasStatus2xxSuccessful();
        campo(r, "$.aplicado", aplicado);
        campo(r, "$.resgatado", resgatado);
        campo(r, "$.valorAtual", atual);
        campo(r, "$.rendimento", rendimento);
    }

    private static void recusado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(422);
        campo(resultado, "$.erro", "REGRA_DE_NEGOCIO");
    }

    private int quantosProdutos(UsuarioLogado quem) {
        return Integer.parseInt(ler(api.listarInvestimentos(quem, false), "$.produtos.length()"));
    }

    // ---------- criar ----------

    @Test
    void criaComJaAplicadoEValorDeHoje() {
        MvcTestResult criado = post(a, "", """
                {"nome":"CDB 2028","tipo":"CDB","instituicao":"Nubank",
                 "jaAplicado":{"aplicado":"2000.00","valorHoje":"2096.10"}}""");

        assertThat(criado).hasStatus(201);
        numeros(criado, "2000.00", "0.00", "2096.10", "96.10");
        campo(criado, "$.dataReferencia", hoje.toString());
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("10000.00");
    }

    @Test
    void criaComAplicacaoNoPassado() {
        // Depois da data de referência do Nubank, para mudar o saldo dele
        jdbc.update("UPDATE conta SET data_referencia = ? WHERE id = ?", hoje.minusDays(30), nubank);
        MvcTestResult criado = post(a, "", comAplicacao(nubank, "500.00", hoje.minusDays(10)));

        assertThat(criado).hasStatus(201);
        numeros(criado, "500.00", "0.00", "500.00", null);
        campo(criado, "$.dataReferencia", hoje.minusDays(10).toString());
        campo(criado, "$.aplicadoInicial", "0.00");
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("9500.00");
    }

    @Test
    void semNenhumaDasFormasOuComAsDuasE400() {
        assertThat(post(a, "", """
                {"nome":"CDB","tipo":"CDB"}""")).hasStatus(400);
        MvcTestResult asDuas = post(a, "", """
                {"nome":"CDB","tipo":"CDB","jaAplicado":{"aplicado":"1.00"},
                 "aplicacao":{"contaId":"%s","valor":"1.00","data":"%s"}}""".formatted(nubank, hoje));
        assertThat(asDuas).hasStatus(400);
        campo(asDuas, "$.erro", "VALIDACAO");
        assertThat(quantosProdutos(a)).isZero();
    }

    @Test
    void aplicacaoRecusadaNaoDeixaOProdutoCriado() {
        recusado(post(a, "", comAplicacao(nubank, "500.00", hoje.plusDays(1))));

        assertThat(quantosProdutos(a)).isZero();
    }

    // ---------- a tabela de exemplos da #290, só pela API ----------

    @Test
    void repeteATabelaDeExemplos() {
        MvcTestResult criado = post(a, "", comAplicacao(nubank, "6000.00", hoje));
        String cdb = "/" + ler(criado, "$.id");
        numeros(criado, "6000.00", "0.00", "6000.00", null);
        numeros(post(a, cdb + "/valores", valor("6300.00", hoje)), "6000.00", "0.00", "6300.00", "300.00");
        numeros(
                post(a, cdb + "/aplicacoes", movimento(nubank, "500.00", hoje, false)),
                "6500.00",
                "0.00",
                "6800.00",
                "300.00");
        numeros(
                post(a, cdb + "/resgates", movimento(nubank, "800.00", hoje, false)),
                "6500.00",
                "800.00",
                "6000.00",
                "300.00");
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("4300.00");

        String acoes = "/" + produto(a, "1000.00");
        numeros(post(a, acoes + "/valores", valor("946.50", hoje)), "1000.00", "0.00", "946.50", "-53.50");

        String total = "/" + produto(a, "1000.00");
        post(a, total + "/valores", valor("1030.00", hoje));
        numeros(
                post(a, total + "/resgates", movimento(nubank, "1050.00", hoje, true)),
                "1000.00",
                "1050.00",
                "0.00",
                "50.00");
    }

    // ---------- recusa desfaz tudo ----------

    @Test
    void escritaRecusadaNaoMudaNada() {
        UUID id = produto(a, "1000.00");
        MvcTestResult resgatado = post(a, "/" + id + "/resgates", movimento(nubank, "600.00", hoje, false));
        String resgate = "/" + id + "/movimentacoes/" + ler(resgatado, "$.historico[0].transferenciaId");

        recusado(put(a, resgate, valor("1000.01", hoje)));
        recusado(put(a, "/" + id, edicao("Outro nome", "599.99")));
        MvcTestResult maior = post(a, "/" + id + "/resgates", movimento(nubank, "400.01", hoje, false));
        recusado(maior);
        campo(
                maior,
                "$.mensagem",
                "Este produto vale R$ 400,00 no ContAI. Atualize o valor antes ou marque que resgatou tudo.");

        MvcTestResult depois = api.detalharInvestimento(a, id);
        numeros(depois, "1000.00", "600.00", "400.00", null);
        campo(depois, "$.nome", "CDB 2028");
        campo(depois, "$.historico.length()", 1);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("10600.00");
    }

    // ---------- editar e excluir ----------

    @Test
    void editaEExcluiMovimentacaoEValor() {
        UUID id = produto(a, "1000.00");
        String cdb = "/" + id;
        MvcTestResult aplicado = post(a, cdb + "/aplicacoes", movimento(nubank, "100.00", hoje, false));
        String aplicacao = cdb + "/movimentacoes/" + ler(aplicado, "$.historico[0].transferenciaId");
        numeros(put(a, aplicacao, valor("150.00", hoje)), "1150.00", "0.00", "1150.00", null);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("9850.00");

        String informado =
                cdb + "/valores/" + ler(post(a, cdb + "/valores", valor("1200.00", hoje)), "$.historico[0].id");
        numeros(post(a, cdb + "/valores", valor("1210.00", hoje)), "1150.00", "0.00", "1210.00", "60.00");
        numeros(put(a, informado, valor("1220.00", hoje)), "1150.00", "0.00", "1220.00", "70.00");
        assertThat(delete(a, informado)).hasStatus(204);
        assertThat(delete(a, aplicacao)).hasStatus(204);

        numeros(api.detalharInvestimento(a, id), "1000.00", "0.00", "1000.00", null);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("10000.00");
        MvcTestResult editado = put(a, cdb, edicao("Novo", "900.00"));
        numeros(editado, "900.00", "0.00", "900.00", null);
        campo(editado, "$.nome", "Novo");
        campo(editado, "$.tipo", "LCI");
    }

    @Test
    void corrigeARespostaDeJaEstavaNoSaldoEElaApareceNoProdutoENoMes() {
        UUID id = produto(a, "1000.00");
        MvcTestResult aplicado = post(a, "/" + id + "/aplicacoes", movimento(nubank, "100.00", hoje, false));
        campo(aplicado, "$.historico[0].incluidoNoSaldoDaConta", false);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("9900.00");
        String aplicacao = "/" + id + "/movimentacoes/" + ler(aplicado, "$.historico[0].transferenciaId");

        MvcTestResult corrigido = put(a, aplicacao, """
                {"valor":"100.00","data":"%s","incluidoNoSaldoDaConta":true}""".formatted(hoje));

        campo(corrigido, "$.historico[0].incluidoNoSaldoDaConta", true);
        numeros(corrigido, "1100.00", "0.00", "1100.00", null);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("10000.00");
        campo(api.lancamentosDoMes(a, YearMonth.from(hoje)), "$[0].incluidoNoSaldoDaConta", true);

        // Sem a resposta, fica a gravada
        campo(put(a, aplicacao, valor("120.00", hoje)), "$.historico[0].incluidoNoSaldoDaConta", true);
        assertThat(api.saldoAtual(a, nubank)).isEqualTo("10000.00");
    }

    @Test
    void arquivaDesarquivaEExcluiComOsValores() {
        UUID id = produto(a, "1000.00");
        assertThat(post(a, "/" + id + "/valores", valor("1001.00", hoje))).hasStatus(201);
        assertThat(post(a, "/" + id + "/arquivar", null)).hasStatus(204);
        recusado(delete(a, "/" + id));
        assertThat(post(a, "/" + id + "/desarquivar", null)).hasStatus(204);
        assertThat(delete(a, "/" + id)).hasStatus(204);

        assertThat(api.detalharInvestimento(a, id)).hasStatus(404);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM valor_produto WHERE conta_id = ?", Integer.class, id))
                .isZero();
    }

    // ---------- duas ao mesmo tempo ----------

    /** Sem a trava, os dois resgates leriam R$ 1.000 e passariam. */
    @RepeatedTest(5)
    void deDoisResgatesAoMesmoTempoSoUmCabe() throws Exception {
        String resgates = "/" + produto(a, "1000.00") + "/resgates";
        CyclicBarrier largada = new CyclicBarrier(2);
        List<CompletableFuture<Integer>> pedidos = Stream.of("800.00", "700.00")
                .map(valor -> CompletableFuture.supplyAsync(() -> {
                    aguardar(largada);
                    return post(a, resgates, movimento(nubank, valor, hoje, false))
                            .getResponse()
                            .getStatus();
                }))
                .toList();

        assertThat(List.of(
                        pedidos.get(0).get(20, TimeUnit.SECONDS), pedidos.get(1).get(20, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(201, 422);
    }

    @Test
    void travarForaDeTransacaoEErro() {
        UUID id = produto(a, "1000.00");

        assertThatThrownBy(() -> contaRepository.buscarInvestimentoTravando(id, a.id()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private static void aguardar(CyclicBarrier barreira) {
        try {
            barreira.await(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- isolamento ----------

    @Test
    void usuarioBNaoEscreveNoProdutoDeAEmNenhumaRota() {
        UUID id = produto(a, "1000.00");
        String cdb = "/" + id;
        String aplicacao = cdb + "/movimentacoes/"
                + ler(
                        post(a, cdb + "/aplicacoes", movimento(nubank, "100.00", hoje, false)),
                        "$.historico[0].transferenciaId");
        String informado =
                cdb + "/valores/" + ler(post(a, cdb + "/valores", valor("1200.00", hoje)), "$.historico[0].id");
        UUID contaDeB = api.conta(b, "50.00");

        List<MvcTestResult> tentativas = List.of(
                put(b, cdb, edicao("Invasão", "1.00")),
                post(b, cdb + "/aplicacoes", movimento(contaDeB, "1.00", hoje, false)),
                post(b, cdb + "/resgates", movimento(contaDeB, "1.00", hoje, false)),
                post(b, cdb + "/resgates", movimento(contaDeB, "1.00", hoje, true)),
                put(b, aplicacao, valor("1.00", hoje)),
                delete(b, aplicacao),
                post(b, cdb + "/valores", valor("1.00", hoje)),
                put(b, informado, valor("1.00", hoje)),
                delete(b, informado),
                post(b, cdb + "/arquivar", null),
                post(b, cdb + "/desarquivar", null),
                delete(b, cdb));

        assertThat(tentativas).allSatisfy(t -> {
            assertThat(t).hasStatus(404);
            campo(t, "$.erro", "NAO_ENCONTRADO");
        });
        MvcTestResult depois = api.detalharInvestimento(a, id);
        numeros(depois, "1100.00", "0.00", "1200.00", "100.00");
        campo(depois, "$.nome", "CDB 2028");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("50.00");
    }

    @Test
    void produtoDeAComContaDeBE404() {
        String cdb = "/" + produto(a, "1000.00");
        UUID contaDeB = api.conta(b, "50.00");

        assertThat(post(a, "", comAplicacao(contaDeB, "1.00", hoje))).hasStatus(404);
        assertThat(post(a, cdb + "/aplicacoes", movimento(contaDeB, "1.00", hoje, false)))
                .hasStatus(404);
        assertThat(post(a, cdb + "/resgates", movimento(contaDeB, "1.00", hoje, false)))
                .hasStatus(404);
        assertThat(quantosProdutos(a)).isEqualTo(1);
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("50.00");
    }

    @Test
    void movimentacaoEValorDeOutroProdutoE404() {
        String cdb = "/" + produto(a, "1000.00");
        String outro = "/" + produto(a, "1000.00");
        String transferencia = ler(
                post(a, outro + "/aplicacoes", movimento(nubank, "100.00", hoje, false)),
                "$.historico[0].transferenciaId");
        String informado = ler(post(a, outro + "/valores", valor("1.00", hoje)), "$.historico[0].id");

        assertThat(put(a, cdb + "/movimentacoes/" + transferencia, valor("1.00", hoje)))
                .hasStatus(404);
        assertThat(delete(a, cdb + "/movimentacoes/" + transferencia)).hasStatus(404);
        assertThat(put(a, cdb + "/valores/" + informado, valor("1.00", hoje))).hasStatus(404);
        assertThat(delete(a, cdb + "/valores/" + informado)).hasStatus(404);
    }
}
