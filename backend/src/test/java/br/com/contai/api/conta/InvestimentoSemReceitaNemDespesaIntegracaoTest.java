package br.com.contai.api.conta;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Cada linha da tabela da issue #289: numa conta de investimento, o dinheiro só entra ou sai por transferência (ADR
 * 0030). O que já existia nela continua, e pode ser consertado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class InvestimentoSemReceitaNemDespesaIntegracaoTest {

    private static final String USE_TRANSFERENCIA =
            "Conta de investimento não recebe receita nem despesa. Use aplicação ou resgate.";
    private static final String ESCOLHA_OUTRA =
            "Conta de investimento não recebe receita nem despesa. Escolha outra conta.";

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
    YearMonth mes;
    UUID comum;
    UUID cdb;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mes = YearMonth.from(hoje);
        comum = api.conta(a, "1000.00");
        cdb = api.contaDeInvestimento(a, "CDB", "500.00");
    }

    /** A API não cria mais o dado antigo: ele nasce numa conta comum, que depois vira investimento no banco. */
    private void virarInvestimento(UUID contaId) {
        jdbc.update("UPDATE conta SET tipo = 'INVESTIMENTO', produto = 'CDB' WHERE id = ?", contaId);
    }

    private String valorAtual(UsuarioLogado quem, UUID produto) {
        return ApiFinanceira.ler(api.detalharInvestimento(quem, produto), "$.valorAtual");
    }

    private static void recusado(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    // ---------- receita e despesa ----------

    @Test
    void naoCriaReceitaNemDespesa() {
        recusado(api.criarLancamento(a, cdb, "RECEITA", "10.00", hoje, "Rendimento"), USE_TRANSFERENCIA);
        recusado(api.criarLancamento(a, cdb, "DESPESA", "-10.00", hoje, "Taxa"), USE_TRANSFERENCIA);

        assertThat(valorAtual(a, cdb)).isEqualTo("500.00");
    }

    @Test
    void aAntigaNaoSeEditaMasTrocaDeCategoriaESeExclui() {
        UUID antiga = api.despesa(a, comum, hoje);
        UUID lazer = api.categoria(a, "Lazer " + UUID.randomUUID(), "DESPESA");
        virarInvestimento(comum);

        recusado(api.editarLancamento(a, antiga, "-20.00", hoje), USE_TRANSFERENCIA);
        assertThat(valorAtual(a, comum)).isEqualTo("990.00");

        assertThat(api.trocarCategoria(a, antiga, lazer)).hasStatusOk();
        assertThat(api.excluirLancamento(a, antiga)).hasStatus(204);
        assertThat(valorAtual(a, comum)).isEqualTo("1000.00");
    }

    @Test
    void excluirReceitaAnteriorAReferenciaRecalculaOSaldoInicial() {
        UUID antiga = api.lancamento(a, comum, "RECEITA", "100.00", hoje.minusDays(5), null);
        virarInvestimento(comum);
        assertThat(saldoInicial(comum)).isEqualTo("900.00");

        assertThat(api.excluirLancamento(a, antiga)).hasStatus(204);

        assertThat(saldoInicial(comum)).isEqualTo("1000.00");
        assertThat(valorAtual(a, comum)).isEqualTo("1000.00");
    }

    private String saldoInicial(UUID contaId) {
        return jdbc.queryForObject(
                "SELECT valor::text FROM lancamento WHERE conta_id = ? AND tipo = 'SALDO_INICIAL'",
                String.class,
                contaId);
    }

    // ---------- recorrência ----------

    @Test
    void recorrenciaNaoECriadaNemTrocadaParaInvestimento() {
        recusado(api.criarSalario(a, cdb, null, mes), ESCOLHA_OUTRA);

        UUID salario = api.salario(a, comum, null, mes);
        recusado(api.editarSalario(a, salario, cdb, null), ESCOLHA_OUTRA);
    }

    @Test
    void aAntigaSoSeEditaTrocandoAContaMasSePulaEncerraEExclui() {
        UUID salario = api.salario(a, comum, null, mes);
        virarInvestimento(comum);

        recusado(api.editarSalario(a, salario, comum, null), ESCOLHA_OUTRA);
        assertThat(api.pular(a, salario, mes)).hasStatus2xxSuccessful();
        assertThat(api.encerrar(a, salario, mes.plusMonths(1))).hasStatusOk();
        assertThat(api.editarSalario(a, salario, api.conta(a, "0.00"), null)).hasStatusOk();
        assertThat(api.excluirRecorrencia(a, salario)).hasStatus(204);
    }

    @Test
    void previstoNaoEConfirmadoEmInvestimento() {
        UUID salario = api.salario(a, comum, null, mes);

        recusado(api.confirmar(a, salario, mes, "4000.00", hoje, cdb, false), USE_TRANSFERENCIA);

        // Continua pendente: dá para confirmar numa conta comum
        assertThat(api.confirmar(a, salario, mes, "4000.00", hoje, comum, false))
                .hasStatus(201);
    }

    // ---------- o que não muda ----------

    @Test
    void aplicacaoEResgateContinuam() {
        api.aplicar(a, comum, cdb, "300.00", hoje);
        api.resgatar(a, cdb, comum, "100.00", hoje);

        assertThat(api.saldoAtual(a, comum)).isEqualTo("800.00");
        assertThat(valorAtual(a, cdb)).isEqualTo("700.00");
    }

    @Test
    void investimentoDeOutroUsuarioE404AntesDe422() {
        UUID cdbDeB = api.contaDeInvestimento(b, "CDB", "500.00");
        UUID salario = api.salario(a, comum, null, mes);

        assertThat(api.criarLancamento(a, cdbDeB, "RECEITA", "10.00", hoje, "Invasão"))
                .hasStatus(404);
        assertThat(api.criarSalario(a, cdbDeB, null, mes)).hasStatus(404);
        assertThat(api.editarSalario(a, salario, cdbDeB, null)).hasStatus(404);
        assertThat(api.confirmar(a, salario, mes, "4000.00", hoje, cdbDeB, false))
                .hasStatus(404);
        assertThat(valorAtual(b, cdbDeB)).isEqualTo("500.00");
    }
}
