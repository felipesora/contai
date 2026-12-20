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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * {@code GET /api/painel/gastos-por-categoria} com o banco e o filtro de segurança reais (issue #185). O relógio é o
 * real: tudo cai no mês atual. Cartão, parcelas, estorno e o mês da fatura paga estão no
 * GastosPorCategoriaUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelGastosPorCategoriaIntegracaoTest {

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

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
    }

    /** Hortifruti com 100 pagos e 80 previstos, 45 sem categoria e uma receita, que não entra; devolve o Hortifruti. */
    private UUID montarMesDe(UsuarioLogado quem) {
        UUID conta = api.conta(quem, "3000.00");
        UUID hortifruti = api.categoria(quem, "Hortifruti", "DESPESA");
        api.lancamento(quem, conta, "DESPESA", "-100.00", hoje, hortifruti);
        api.lancamento(quem, conta, "DESPESA", "-45.00", hoje, null);
        api.lancamento(quem, conta, "RECEITA", "5000.00", hoje, null);
        assertThat(api.criarRecorrencia(quem, """
                {"nome":"Feira","tipo":"DESPESA","valor":"-80.00","contaId":"%s","categoriaId":"%s",
                 "frequencia":"MENSAL","regra":{"tipo":"DIA_FIXO","numero":15},"inicio":"%s"}""".formatted(conta, hortifruti, mesAtual)))
                .hasStatus(201);
        return hortifruti;
    }

    private static void requisicaoInvalida(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(400).bodyJson().extractingPath("$.erro").isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void somaPagoEPrevistoPorCategoria() {
        UUID hortifruti = montarMesDe(a);

        assertThat(api.gastosPorCategoria(a, mesAtual.toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                [{"categoria":{"id":"%s","nome":"Hortifruti"},"pago":"100.00","previsto":"80.00"},
                 {"categoria":null,"pago":"45.00","previsto":"0.00"}]""".formatted(hortifruti));
    }

    @Test
    void categoriaArquivadaContinuaAparecendo() {
        UUID hortifruti = montarMesDe(a);
        assertThat(api.arquivarCategoria(a, hortifruti)).hasStatus(204);

        assertThat(api.gastosPorCategoria(a, mesAtual.toString()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].categoria.nome")
                .isEqualTo("Hortifruti");
    }

    @Test
    void mesSemNadaVemVazio() {
        assertThat(api.gastosPorCategoria(a, mesAtual.minusMonths(1).toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("[]");
    }

    @Test
    void mesInvalidoE400() {
        requisicaoInvalida(api.gastosPorCategoria(a, "2027-13"));
        requisicaoInvalida(api.gastosPorCategoria(a, "janeiro"));
        assertThat(mvc.get()
                        .uri("/api/painel/gastos-por-categoria")
                        .cookie(a.sessao().access())
                        .exchange())
                .hasStatus(400);
    }

    @Test
    void maisDeVinteEQuatroMesesAFrenteE422() {
        assertThat(api.gastosPorCategoria(a, mesAtual.plusMonths(24).toString()))
                .hasStatusOk();

        assertThat(api.gastosPorCategoria(a, mesAtual.plusMonths(25).toString()))
                .hasStatus(422);
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get()
                        .uri("/api/painel/gastos-por-categoria?mes={mes}", mesAtual.toString())
                        .exchange())
                .hasStatus(401);
    }

    @Test
    void nadaDeBEntraNaRespostaDeA() {
        montarMesDe(b);

        assertThat(api.gastosPorCategoria(a, mesAtual.toString()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("[]");
    }
}
