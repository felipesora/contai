package br.com.contai.api.recorrencia;

import static br.com.contai.api.support.ApiFinanceira.corpo;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Confirmar previsto, encerrar e excluir recorrência com o filtro de segurança real (issue #154). O relógio é o real:
 * o salário começa no mês atual e a confirmação usa a data de hoje, que conta no mês atual seja qual for o dia. A
 * conta é criada hoje, então hoje também é a data de referência dela (ADR 0022).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ConfirmarPrevistoIntegracaoTest {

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
    UsuarioLogado usuario;
    LocalDate hoje;
    YearMonth mesAtual;
    YearMonth proximo;
    UUID conta;
    UUID categoria;
    UUID salario;

    @BeforeEach
    void criarSalario() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
        proximo = mesAtual.plusMonths(1);
        conta = api.conta(usuario, "100.00");
        categoria = api.categoriaChamada(usuario, "Salário", "RECEITA");
        salario = api.salario(usuario, conta, categoria, mesAtual);
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    private static void regraDeNegocio(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(422).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
    }

    private MvcTestResult confirmarHoje(YearMonth mes) {
        return api.confirmar(usuario, salario, mes, "4000.00", hoje, conta, false);
    }

    private List<String> ids(MvcTestResult resultado, String caminho) {
        assertThat(resultado).hasStatusOk();
        return JsonPath.read(corpo(resultado), caminho);
    }

    /** Linhas de ocorrência desta recorrência no banco: o ON DELETE CASCADE da V5 apaga junto com ela. */
    private int linhasDeOcorrencia() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM recorrencia_ocorrencia WHERE recorrencia_id = ?", Integer.class, salario);
    }

    // ---------- confirmar ----------

    @Test
    void respondeComOLancamentoESemCompra() {
        MvcTestResult resultado = confirmarHoje(mesAtual);

        assertThat(resultado).hasStatus(201).bodyJson().isLenientlyEqualTo("""
                {"lancamento":{"contaId":"%s","tipo":"RECEITA","valor":"4000.00","data":"%s",
                  "descricao":"Salário","transferenciaId":null,"incluidoNoSaldoInicial":false,
                  "outraConta":null,"categoria":{"id":"%s","nome":"Salário"}},
                 "compra":null}""".formatted(conta, hoje, categoria));
    }

    @Test
    void confirmarMudaSaldoExtratoLancamentosDoMesETotais() {
        UUID lancamento = api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("4100.00");
        assertThat(ids(api.listarLancamentos(usuario, conta, mesAtual), "$[*].id"))
                .contains(lancamento.toString());
        assertThat(ids(api.lancamentosDoMes(usuario, mesAtual), "$[*].id")).contains(lancamento.toString());
        assertThat(ids(api.totaisDoMes(usuario, mesAtual), "$[?(@.categoria.nome == 'Salário')].total"))
                .containsExactly("4000.00");
        assertThat(api.previstos(usuario, mesAtual))
                .bodyJson()
                .extractingPath("$.doMes[?(@.lancamentoId == '%s')].situacao".formatted(lancamento))
                .asArray()
                .containsExactly("CONFIRMADO");
    }

    @Test
    void incluidoNoSaldoInformadoNaoContaDuasVezes() {
        assertThat(api.confirmar(usuario, salario, mesAtual, "4000.00", hoje, conta, true))
                .hasStatus(201);

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("100.00");
    }

    @Test
    void corrigirValorEContaNaoMudaOCadastro() {
        UUID outra = api.conta(usuario, "0.00");

        api.confirmado(usuario, salario, mesAtual, "4321.00", hoje, outra);

        assertThat(api.saldoAtual(usuario, outra)).isEqualTo("4321.00");
        assertThat(api.listarRecorrencias(usuario)).bodyJson().isLenientlyEqualTo("""
                [{"id":"%s","valor":"4000.00","conta":{"id":"%s"}}]""".formatted(salario, conta));
    }

    @Test
    void confirmarAntesDaDataPrevista() {
        assertThat(confirmarHoje(proximo)).hasStatus(201);
    }

    @Test
    void confirmarComACategoriaArquivada() {
        assertThat(api.arquivarCategoria(usuario, categoria)).hasStatus2xxSuccessful();

        assertThat(confirmarHoje(mesAtual))
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.lancamento.categoria.id")
                .isEqualTo(categoria.toString());
    }

    @Test
    void excluirOLancamentoVoltaOPrevistoComADataAjustadaEConfirmaDeNovo() {
        LocalDate dia20 = proximo.atDay(20);
        assertThat(api.ajustarData(usuario, salario, proximo, dia20)).hasStatus(204);
        UUID lancamento = api.confirmado(usuario, salario, proximo, "4000.00", hoje, conta);

        assertThat(api.excluirLancamento(usuario, lancamento)).hasStatus(204);

        assertThat(api.previstos(usuario, proximo)).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"mesReferencia":"%s","situacao":"PREVISTO","data":"%s","dataAjustada":true,
                  "lancamentoId":null}]}""".formatted(proximo, dia20));
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("100.00");
        assertThat(confirmarHoje(proximo)).hasStatus(201);
    }

    @Test
    void cicloCompleto() {
        UUID primeiro = api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);
        assertThat(api.excluirLancamento(usuario, primeiro)).hasStatus(204);
        api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);

        assertThat(api.encerrar(usuario, salario, mesAtual))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.fim")
                .isEqualTo(mesAtual.toString());
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("4100.00");
        assertThat(api.previstos(usuario, proximo))
                .bodyJson()
                .extractingPath("$.doMes")
                .asArray()
                .isEmpty();
    }

    // ---------- 422 e 400 ----------

    @Test
    void confirmarDeNovoE422() {
        api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);

        regraDeNegocio(confirmarHoje(mesAtual), "Este mês já foi confirmado.");
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("4100.00");
    }

    @Test
    void confirmarPuladoE422() {
        api.pular(usuario, salario, proximo);

        regraDeNegocio(confirmarHoje(proximo), "Este mês foi pulado. Desfaça o pulo para confirmar.");
    }

    @Test
    void dataFuturaE422() {
        regraDeNegocio(api.confirmar(usuario, salario, proximo, "4000.00", hoje.plusDays(1), conta, false));
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("100.00");
    }

    @Test
    void valorComSinalErradoE422() {
        regraDeNegocio(api.confirmar(usuario, salario, mesAtual, "-4000.00", hoje, conta, false));
    }

    @Test
    void contaArquivadaE422() {
        UUID arquivada = api.conta(usuario, "0.00");
        assertThat(api.arquivarConta(usuario, arquivada)).hasStatus2xxSuccessful();

        regraDeNegocio(api.confirmar(usuario, salario, mesAtual, "4000.00", hoje, arquivada, false));
    }

    @Test
    void valorEmOutroFormatoE400() {
        assertThat(api.confirmar(usuario, salario, mesAtual, "4.000,00", hoje, conta, false))
                .hasStatus(400);
    }

    @Test
    void mesForaDaRecorrenciaE404() {
        assertThat(confirmarHoje(mesAtual.minusMonths(1))).hasStatus(404);
    }

    // ---------- encerrar ----------

    @Test
    void encerrarNumMesPassadoDescartaOsAtrasadosDepoisDele() {
        jdbc.update(
                "UPDATE recorrencia SET inicio = ? WHERE id = ?",
                mesAtual.minusMonths(3).atDay(1),
                salario);

        assertThat(api.encerrar(usuario, salario, mesAtual.minusMonths(3)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.encerrada")
                .isEqualTo(true);

        assertThat(ids(api.previstos(usuario, mesAtual), "$.atrasados[*].mesReferencia"))
                .containsExactly(mesAtual.minusMonths(3).toString());
        assertThat(ids(api.listarRecorrenciasEncerradas(usuario), "$[*].id")).containsExactly(salario.toString());
    }

    @Test
    void encerrarAntesDoUltimoConfirmadoE422() {
        api.confirmado(usuario, salario, proximo, "4000.00", hoje, conta);

        regraDeNegocio(api.encerrar(usuario, salario, mesAtual));
    }

    @Test
    void encerrarAntesDoInicioE422() {
        regraDeNegocio(api.encerrar(usuario, salario, mesAtual.minusMonths(1)));
    }

    @Test
    void encerrarJaEncerradaE422() {
        jdbc.update(
                "UPDATE recorrencia SET inicio = ? WHERE id = ?",
                mesAtual.minusMonths(3).atDay(1),
                salario);
        assertThat(api.encerrar(usuario, salario, mesAtual.minusMonths(1))).hasStatusOk();

        regraDeNegocio(api.encerrar(usuario, salario, mesAtual.minusMonths(2)), "A recorrência já está encerrada.");
    }

    // ---------- excluir ----------

    @Test
    void excluirSemConfirmadoApagaTambemAsLinhasDeOcorrencia() {
        api.pular(usuario, salario, proximo);
        assertThat(linhasDeOcorrencia()).isEqualTo(1);

        assertThat(api.excluirRecorrencia(usuario, salario)).hasStatus(204);

        assertThat(linhasDeOcorrencia()).isZero();
        assertThat(ids(api.listarRecorrencias(usuario), "$[*].id")).isEmpty();
    }

    @Test
    void excluirComConfirmadoE422() {
        api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);

        regraDeNegocio(api.excluirRecorrencia(usuario, salario));
        assertThat(ids(api.listarRecorrencias(usuario), "$[*].id")).containsExactly(salario.toString());
    }

    @Test
    void excluirDepoisDeExcluirOLancamentoConfirmadoFunciona() {
        UUID lancamento = api.confirmado(usuario, salario, mesAtual, "4000.00", hoje, conta);
        api.excluirLancamento(usuario, lancamento);

        assertThat(api.excluirRecorrencia(usuario, salario)).hasStatus(204);
    }
}
