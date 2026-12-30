package br.com.contai.api.painel;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * {@code GET /api/painel/posso-comprar} com o banco e o filtro de segurança reais (issue #322). O relógio é o real, e por
 * isso a única ocorrência da renda é pulada: o saldo fica parado, e os números não dependem do dia em que o teste roda.
 * As regras estão no AvaliadorDeCompraTest e no PossoComprarUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelPossoComprarIntegracaoTest {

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
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate hoje;
    YearMonth mesAtual;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
    }

    /** Conta com o saldo dado, criada há tantos dias, e 4.000 por mês de renda sem nenhum movimento. */
    private UUID montar(UsuarioLogado quem, String saldo, int diasDeUso) {
        UUID conta = api.conta(quem, saldo);
        envelhecer(conta, diasDeUso);
        MvcTestResult criada = api.criarRecorrencia(quem, """
                {"nome":"Salário","tipo":"RECEITA","valor":"4000.00","contaId":"%s","frequencia":"MENSAL",
                 "regra":{"tipo":"ULTIMO_DIA"},"inicio":"%s","fim":"%s"}""".formatted(conta, mesAtual, mesAtual));
        assertThat(criada).hasStatus(201);
        assertThat(api.pular(quem, UUID.fromString(ApiFinanceira.ler(criada, "$.id")), mesAtual))
                .hasStatus2xxSuccessful();
        return conta;
    }

    private void envelhecer(UUID conta, int dias) {
        jdbc.update("UPDATE conta SET criado_em = criado_em - make_interval(days => ?) WHERE id = ?", dias, conta);
    }

    private static void erro(MvcTestResult resultado, int status) {
        assertThat(resultado).hasStatus(status);
    }

    // ---------- resposta ----------

    @Test
    void respostaCompletaAVista() {
        montar(a, "1000.00", 0);

        MvcTestResult resultado = api.possoComprar(a, "valor=400.00&valorAVista=370.00");

        // 630 divididos por 90 dias
        assertThat(resultado).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"situacao":"SO_MOSTRA","recomendada":0,"contaNegativaEm":null,"cabeAVistaEm":null,"avisos":[],
                 "rendimentoParcelando":null,
                 "opcoes":[{"parcelas":0,"total":"370.00","valorDaPrimeiraParcela":null,"valorDasDemais":null,
                   "menorSaldo":"630.00","dataDoMenorSaldo":"%s","sobraPorDia":"7.00","sobraAte":"%s",
                   "percentualDaRenda":null,"impedimento":null,"apertada":false,
                   "conta":{"etapas":[{"ate":"%s","vesperaDeReceber":false,"receitas":"0.00","despesas":"0.00",
                       "faturas":"0.00","compra":"370.00","parcelasPagas":null,"gastoDoDiaADia":null,
                       "sobra":"630.00"}],
                     "vencimentoDaPrimeiraParcela":null,"parcelasAPagar":0,"faltaPagar":"0.00"}}],
                 "considerado":{"saldoAtual":"1000.00","rendaMensal":"4000.00","despesasFixasMensais":"0.00",
                   "parcelasExistentes":null,"limiteDisponivel":null,"gastoDoDiaADiaMensal":null,
                   "diasDeUso":0,"diasConsiderados":0}}""".formatted(
                        hoje.plusDays(90), hoje.plusDays(90), hoje.plusDays(90)));
    }

    @Test
    void comCartaoEHistoricoRecomenda() {
        UUID conta = montar(a, "10000.00", 100);
        UUID cartao = api.cartao(a, "Nubank", conta);
        assertThat(api.criarLancamento(a, conta, "DESPESA", "-900.00", hoje.minusDays(1), "Mercado"))
                .hasStatus(201);

        MvcTestResult resultado = api.possoComprar(a, "valor=1000.00&parcelasMaximas=3&cartaoId=" + cartao);

        assertThat(resultado).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"situacao":"RECOMENDA","recomendada":0,"avisos":["GASTO_BAIXO"],
                 "rendimentoParcelando":{"parcelas":3},
                 "opcoes":[{"parcelas":0},
                   {"parcelas":1,"valorDaPrimeiraParcela":"1000.00","valorDasDemais":null,"percentualDaRenda":25.0},
                   {"parcelas":2,"valorDaPrimeiraParcela":"500.00","valorDasDemais":"500.00"},
                   {"parcelas":3,"valorDaPrimeiraParcela":"333.34","valorDasDemais":"333.33",
                     "conta":{"parcelasAPagar":0,"faltaPagar":"0.00"}}],
                 "considerado":{"gastoDoDiaADiaMensal":"304.17","diasDeUso":100,"diasConsiderados":90}}""");
    }

    @Test
    void asParcelasExistentesExplicamOPercentualDe1x() {
        UUID cartao = api.cartao(a, "Nubank", montar(a, "1000.00", 0));
        api.compra(a, cartao, 3, hoje); // 3x de 100, a partir da fatura atual
        String faturaAtual = ApiFinanceira.ler(api.listarCartoes(a), "$[0].faturaAtual.mesReferencia");

        // 100 + 400 = 500 de 4.000
        assertThat(api.possoComprar(a, "valor=400.00&parcelasMaximas=1&cartaoId=" + cartao))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"opcoes":[{"parcelas":0},{"parcelas":1,"percentualDaRenda":12.5}],
                         "considerado":{"parcelasExistentes":{"mes":"%s","valor":"100.00"}}}""".formatted(faturaAtual));
    }

    @Test
    void asOutrasSituacoes() {
        assertThat(api.possoComprar(a, "valor=10"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"situacao\":\"SEM_RENDA\",\"recomendada\":null,\"opcoes\":[]}");

        montar(a, "1000.00", 100);
        assertThat(api.possoComprar(a, "valor=1000.01"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"situacao\":\"ESPERAR\",\"recomendada\":null}");

        montar(b, "-1.00", 0);
        assertThat(api.possoComprar(b, "valor=10"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo(
                        "{\"situacao\":\"CONTA_NEGATIVA\",\"contaNegativaEm\":\"%s\"}".formatted(hoje.plusDays(90)));
    }

    // ---------- parâmetros ----------

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "valor=",
                "valor=abc",
                "valor=-10",
                "valor=10,00",
                "valor=10.001",
                "valor=12345678901",
                "valor=10&valorAVista=x",
                "valor=10&parcelasMaximas=0",
                "valor=10&parcelasMaximas=13",
                "valor=10&parcelasMaximas=dois",
                "valor=10&cartaoId=123"
            })
    void formatoInvalidoE400(String parametros) {
        erro(api.possoComprar(a, parametros), 400);
    }

    @Test
    void regraDeNegocioE422() {
        UUID conta = montar(a, "1000.00", 0);
        UUID cartao = api.cartao(a, "Nubank", conta);
        assertThat(api.arquivarCartao(a, cartao)).hasStatus2xxSuccessful();

        erro(api.possoComprar(a, "valor=0"), 422);
        erro(api.possoComprar(a, "valor=10&valorAVista=0.00"), 422);
        erro(api.possoComprar(a, "valor=10&valorAVista=10.01"), 422);
        erro(api.possoComprar(a, "valor=10&cartaoId=" + cartao), 422);
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get().uri("/api/painel/posso-comprar?valor=10").exchange())
                .hasStatus(401);
    }

    // ---------- isolamento e gravação ----------

    @Test
    void cartaoDeBE404ParaA() {
        montar(a, "1000.00", 0);
        UUID cartaoDeB = api.cartao(b, "Nubank", api.conta(b, "1000.00"));

        erro(api.possoComprar(a, "valor=10&cartaoId=" + cartaoDeB), 404);
        erro(api.possoComprar(a, "valor=10&cartaoId=" + UUID.randomUUID()), 404);
    }

    @Test
    void nenhumDadoDeBMudaARespostaDeA() {
        UUID cartaoDeA = api.cartao(a, "Nubank", montar(a, "1000.00", 40));
        String parametros = "valor=300.00&cartaoId=" + cartaoDeA;
        String antes = ApiFinanceira.corpo(api.possoComprar(a, parametros));

        UUID contaDeB = montar(b, "9000.00", 200);
        api.compra(b, api.cartao(b, "Itaú", contaDeB), 3, hoje);
        api.despesa(b, contaDeB, hoje.minusDays(1));
        api.netflix(b, UUID.fromString(ApiFinanceira.ler(api.listarCartoes(b), "$[0].id")), mesAtual);

        assertThat(ApiFinanceira.corpo(api.possoComprar(a, parametros))).isEqualTo(antes);
    }

    @Test
    void nadaEGravado() {
        UUID cartao = api.cartao(a, "Nubank", montar(a, "1000.00", 0));
        api.compra(a, cartao, 3, hoje);
        List<Integer> antes = quantidades();

        assertThat(api.possoComprar(a, "valor=300.00&cartaoId=" + cartao)).hasStatusOk();

        assertThat(quantidades()).isEqualTo(antes);
    }

    private List<Integer> quantidades() {
        return List.of("compra", "lancamento", "fatura", "recorrencia_ocorrencia").stream()
                .map(tabela -> jdbc.queryForObject("SELECT count(*) FROM " + tabela, Integer.class))
                .toList();
    }
}
