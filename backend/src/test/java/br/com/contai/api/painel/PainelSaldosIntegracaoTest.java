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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * {@code GET /api/painel/saldos} com o filtro de segurança real (issue #183). O relógio é o real, então tudo é do mês
 * seguinte ao de hoje: as recorrências caem no dia 15 dele, e a compra de hoje, num cartão que fecha 5 e vence 10, vence
 * no mês atual ou nele. As contas da regra estão no SaldosDoPainelUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelSaldosIntegracaoTest {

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

    ApiFinanceira api;
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate hoje;
    YearMonth mesAtual;
    YearMonth proximo;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
        proximo = mesAtual.plusMonths(1);
    }

    /** Saldo de 3.000, receita de 500, despesa de 800 e uma compra de 300 no cartão. */
    private void montarMesDe(UsuarioLogado quem) {
        UUID conta = api.conta(quem, "3000.00");
        api.contaDeInvestimento(quem, "Reserva", "10000.00");
        recorrencia(quem, "Freela", "RECEITA", "500.00", conta);
        recorrencia(quem, "Aluguel", "DESPESA", "-800.00", conta);
        api.compra(quem, api.cartao(quem, "Nubank", conta), 1, hoje);
    }

    private void recorrencia(UsuarioLogado quem, String nome, String tipo, String valor, UUID conta) {
        assertThat(api.criarRecorrencia(quem, """
                {"nome":"%s","tipo":"%s","valor":"%s","contaId":"%s","frequencia":"MENSAL",
                 "regra":{"tipo":"DIA_FIXO","numero":15},"inicio":"%s"}""".formatted(nome, tipo, valor, conta, proximo)))
                .hasStatus(201);
    }

    private static void requisicaoInvalida(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(400).bodyJson().extractingPath("$.erro").isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void somaOsCardsDoMesSeguinte() {
        montarMesDe(a);

        assertThat(api.saldosDoPainel(a, proximo.toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"mes":"%s","saldoAtual":"3000.00","totalInvestido":"10000.00",
                 "rendimentoInvestido":null,"temInvestimentos":true,
                 "previsto":{"saldo":"2400.00","receitas":"500.00","despesas":"-800.00","faturas":"-300.00"}}""".formatted(proximo));
    }

    @Test
    void mesPassadoVemSemPrevisto() {
        montarMesDe(a);

        assertThat(api.saldosDoPainel(a, mesAtual.minusMonths(1).toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"mes":"%s","saldoAtual":"3000.00","totalInvestido":"10000.00",
                 "rendimentoInvestido":null,"temInvestimentos":true,"previsto":null}""".formatted(mesAtual.minusMonths(1)));
    }

    @Test
    void mesInvalidoE400() {
        requisicaoInvalida(api.saldosDoPainel(a, "2027-13"));
        requisicaoInvalida(api.saldosDoPainel(a, "janeiro"));
        assertThat(mvc.get()
                        .uri("/api/painel/saldos")
                        .cookie(a.sessao().access())
                        .exchange())
                .hasStatus(400);
    }

    @Test
    void maisDeVinteEQuatroMesesAFrenteE422() {
        assertThat(api.saldosDoPainel(a, mesAtual.plusMonths(24).toString())).hasStatusOk();

        assertThat(api.saldosDoPainel(a, mesAtual.plusMonths(25).toString()))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Escolha um mês até 24 meses à frente.");
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get()
                        .uri("/api/painel/saldos?mes={mes}", proximo.toString())
                        .exchange())
                .hasStatus(401);
    }

    // ---------- total investido (issue #295) ----------

    @Test
    void totalInvestidoIgualAoDaTelaInvestimentosEmQualquerMes() {
        informar(a, api.contaDeInvestimento(a, "Subiu", "1000.00"), "1030.00");
        informar(a, api.contaDeInvestimento(a, "Caiu", "500.00"), "400.00");
        api.contaDeInvestimento(a, "Nunca atualizado", "200.00");
        UUID arquivado = api.contaDeInvestimento(a, "Arquivado", "900.00");
        informar(a, arquivado, "950.00");
        api.arquivarInvestimento(a, arquivado);

        MvcTestResult investimentos = api.listarInvestimentos(a, false);
        String total = ApiFinanceira.ler(investimentos, "$.total.valorAtual");
        String rendimento = ApiFinanceira.ler(investimentos, "$.total.rendimento");

        assertThat(total).isEqualTo("1630.00");
        assertThat(rendimento).isEqualTo("-70.00");
        for (YearMonth mes : List.of(mesAtual.minusMonths(1), mesAtual, proximo)) {
            MvcTestResult painel = api.saldosDoPainel(a, mes.toString());
            assertThat(ApiFinanceira.ler(painel, "$.totalInvestido")).isEqualTo(total);
            assertThat(ApiFinanceira.ler(painel, "$.rendimentoInvestido")).isEqualTo(rendimento);
        }
    }

    @Test
    void informarValorNaoMudaSaldoAtualPrevistoNemGraficos() {
        montarMesDe(a);
        UUID produto = api.contaDeInvestimento(a, "CDB", "1000.00");
        api.aplicar(a, api.conta(a, "800.00"), produto, "300.00", hoje);
        String ano = String.valueOf(hoje.getYear());
        MvcTestResult antes = api.saldosDoPainel(a, proximo.toString());
        String meses = ApiFinanceira.corpo(api.mesesDoPainel(a, ano));

        informar(a, produto, "1500.00");

        MvcTestResult depois = api.saldosDoPainel(a, proximo.toString());
        for (String campo :
                List.of("saldoAtual", "previsto.saldo", "previsto.receitas", "previsto.despesas", "previsto.faturas")) {
            assertThat(ApiFinanceira.ler(depois, "$." + campo)).isEqualTo(ApiFinanceira.ler(antes, "$." + campo));
        }
        assertThat(ApiFinanceira.corpo(api.mesesDoPainel(a, ano))).isEqualTo(meses);
        assertThat(ApiFinanceira.ler(depois, "$.totalInvestido")).isEqualTo("11500.00");
        assertThat(ApiFinanceira.ler(depois, "$.rendimentoInvestido")).isEqualTo("200.00");
    }

    private void informar(UsuarioLogado quem, UUID produto, String valor) {
        assertThat(api.escreverInvestimento(
                        quem, HttpMethod.POST, "/" + produto + "/valores", """
                {"valor":"%s","data":"%s"}""".formatted(valor, hoje)))
                .hasStatus2xxSuccessful();
    }

    @Test
    void nadaDeBEntraNaSomaDeA() {
        montarMesDe(b);
        informar(b, api.contaDeInvestimento(b, "CDB de B", "100.00"), "130.00");

        assertThat(api.saldosDoPainel(a, proximo.toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"mes":"%s","saldoAtual":"0.00","totalInvestido":"0.00",
                 "rendimentoInvestido":null,"temInvestimentos":false,
                 "previsto":{"saldo":"0.00","receitas":"0.00","despesas":"0.00","faturas":"0.00"}}""".formatted(proximo));
    }
}
