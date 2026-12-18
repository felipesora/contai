package br.com.contai.api.recorrencia;

import static br.com.contai.api.support.ApiFinanceira.corpo;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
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
 * Previstos com o filtro de segurança real (issue #153, ADR 0026). O relógio é o real, então o salário começa no mês
 * que vem: assim ele nunca está atrasado nem a confirmar, seja qual for o dia em que o teste roda. O que depende de
 * "hoje" (atrasado, a confirmar) fica nos testes da {@code CalculadoraDePrevistos}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PrevistosIntegracaoTest {

    private static final DateTimeFormatter BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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
    LocalDate dataPelaRegra;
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
        dataPelaRegra = RegraDeData.diaUtil(5).dataEm(proximo, TipoMovimento.RECEITA);
        conta = api.conta(usuario, "100.00");
        categoria = api.categoriaChamada(usuario, "Salário", "RECEITA");
        salario = api.salario(usuario, conta, categoria, proximo);
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    /** O único previsto do mês, depois de conferir que é um só. */
    private MvcTestResult unicoDoMes(YearMonth mes) {
        MvcTestResult resultado = api.previstos(usuario, mes);
        assertThat(resultado)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.doMes")
                .asArray()
                .hasSize(1);
        return resultado;
    }

    // ---------- listar ----------

    @Test
    void previstoTemOsDadosDaRecorrencia() {
        MvcTestResult resultado = unicoDoMes(proximo);

        assertThat(resultado).bodyJson().extractingPath("$.atrasados").asArray().isEmpty();
        assertThat(resultado).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"recorrenciaId":"%s","mesReferencia":"%s","nome":"Salário","tipo":"RECEITA",
                  "situacao":"PREVISTO","data":"%s","dataAjustada":false,"valor":"4000.00",
                  "conta":{"id":"%s","arquivada":false},"categoria":{"id":"%s","nome":"Salário"},
                  "lancamentoId":null}]}""".formatted(
                        salario, proximo, dataPelaRegra, conta, categoria));
    }

    @Test
    void mesQueNaoTemPrevistoVemVazio() {
        MvcTestResult resultado = api.previstos(usuario, mesAtual);

        assertThat(resultado)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.doMes")
                .asArray()
                .isEmpty();
    }

    @Test
    void atrasadoApareceEmQualquerMes() {
        // A API só cria a partir do mês atual; aqui o salário passa a ter começado dois meses atrás
        jdbc.update(
                "UPDATE recorrencia SET inicio = ? WHERE id = ?",
                mesAtual.minusMonths(2).atDay(1),
                salario);

        for (YearMonth mes : List.of(mesAtual, proximo, proximo.plusMonths(6))) {
            MvcTestResult resultado = api.previstos(usuario, mes);
            assertThat(resultado).hasStatusOk();
            List<String> atrasados = JsonPath.read(corpo(resultado), "$.atrasados[*].mesReferencia");
            assertThat(atrasados)
                    .startsWith(
                            mesAtual.minusMonths(2).toString(),
                            mesAtual.minusMonths(1).toString());
            List<String> situacoes = JsonPath.read(corpo(resultado), "$.atrasados[*].situacao");
            assertThat(situacoes).containsOnly("ATRASADO");
        }
    }

    @Test
    void mesEmOutroFormatoE400() {
        assertThat(api.previstos(usuario, "01/2027")).hasStatus(400);
    }

    // ---------- pular ----------

    @Test
    void pularEDesfazerOPulo() {
        assertThat(api.pular(usuario, salario, proximo)).hasStatus(204);
        assertThat(unicoDoMes(proximo))
                .bodyJson()
                .extractingPath("$.doMes[0].situacao")
                .isEqualTo("PULADO");

        assertThat(api.pular(usuario, salario, proximo)).hasStatus(204);
        assertThat(api.desfazerPulo(usuario, salario, proximo)).hasStatus(204);
        assertThat(unicoDoMes(proximo))
                .bodyJson()
                .extractingPath("$.doMes[0].situacao")
                .isEqualTo("PREVISTO");

        assertThat(api.desfazerPulo(usuario, salario, proximo)).hasStatus(204);
    }

    @Test
    void mesForaDaRecorrenciaE404() {
        naoEncontrado(api.pular(usuario, salario, mesAtual));
        naoEncontrado(api.desfazerPulo(usuario, salario, mesAtual));
        naoEncontrado(api.ajustarData(usuario, salario, mesAtual, null));
    }

    @Test
    void recorrenciaQueNaoExisteE404() {
        naoEncontrado(api.pular(usuario, UUID.randomUUID(), proximo));
    }

    // ---------- ajustar a data ----------

    @Test
    void ajustarADataEVoltarParaARegra() {
        LocalDate dia20 = proximo.atDay(20);

        assertThat(api.ajustarData(usuario, salario, proximo, dia20)).hasStatus(204);
        assertThat(unicoDoMes(proximo)).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"data":"%s","dataAjustada":true,"situacao":"PREVISTO"}]}""".formatted(dia20));

        assertThat(api.ajustarData(usuario, salario, proximo, null)).hasStatus(204);
        assertThat(unicoDoMes(proximo)).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"data":"%s","dataAjustada":false}]}""".formatted(dataPelaRegra));
    }

    @Test
    void dataAjustadaParaOutroMesMudaOPrevistoDeMes() {
        LocalDate noOutroMes = proximo.plusMonths(1).atDay(10);

        assertThat(api.ajustarData(usuario, salario, proximo, noOutroMes)).hasStatus(204);

        List<String> doProximo = JsonPath.read(corpo(api.previstos(usuario, proximo)), "$.doMes[*].mesReferencia");
        assertThat(doProximo).doesNotContain(proximo.toString());
        List<String> doSeguinte =
                JsonPath.read(corpo(api.previstos(usuario, proximo.plusMonths(1))), "$.doMes[*].mesReferencia");
        assertThat(doSeguinte).contains(proximo.toString());
    }

    @Test
    void dataAMaisDeUmMesE422() {
        LocalDate primeiro = proximo.minusMonths(1).atDay(1);
        LocalDate ultimo = proximo.plusMonths(1).atEndOfMonth();

        regraDeNegocio(
                api.ajustarData(usuario, salario, proximo, ultimo.plusDays(1)),
                "A data ajustada deve ficar a no máximo um mês do mês de referência: de %s a %s."
                        .formatted(primeiro.format(BR), ultimo.format(BR)));
    }

    @Test
    void ajustarPuladoE422() {
        api.pular(usuario, salario, proximo);

        regraDeNegocio(
                api.ajustarData(usuario, salario, proximo, proximo.atDay(20)),
                "Este mês foi pulado. Desfaça o pulo para ajustar a data.");
    }

    // ---------- confirmado ----------

    @Test
    void confirmadoContaNoMesDoLancamentoENaoPulaNemAjusta() {
        UUID lancamento = confirmar(proximo, "4100.00");

        MvcTestResult doMesAtual = api.previstos(usuario, mesAtual);
        assertThat(doMesAtual).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"recorrenciaId":"%s","mesReferencia":"%s","situacao":"CONFIRMADO","data":"%s",
                  "valor":"4100.00","lancamentoId":"%s"}]}""".formatted(
                        salario, proximo, hoje, lancamento));
        assertThat(api.previstos(usuario, proximo))
                .bodyJson()
                .extractingPath("$.doMes")
                .asArray()
                .isEmpty();

        regraDeNegocio(api.pular(usuario, salario, proximo), "Este mês já foi confirmado e não pode ser pulado.");
        regraDeNegocio(
                api.ajustarData(usuario, salario, proximo, proximo.atDay(20)),
                "Este mês já foi confirmado: mude a data no lançamento.");
    }

    @Test
    void excluirOLancamentoDeixaOMesPendenteDeNovo() {
        UUID lancamento = confirmar(proximo, "4100.00");

        assertThat(api.excluirLancamento(usuario, lancamento)).hasStatus(204);

        assertThat(unicoDoMes(proximo)).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"situacao":"PREVISTO","valor":"4000.00","lancamentoId":null}]}""");
    }

    /**
     * A confirmação pela API é da issue #154; aqui o lançamento vem da API, com a data de hoje, e a ligação com o mês
     * de referência é gravada direto no banco.
     */
    private UUID confirmar(YearMonth mesReferencia, String valor) {
        UUID lancamento = api.lancamento(usuario, conta, "RECEITA", valor, hoje, categoria);
        jdbc.update(
                "INSERT INTO recorrencia_ocorrencia (user_id, recorrencia_id, mes_referencia, lancamento_id)"
                        + " VALUES (?, ?, ?, ?)",
                usuario.id(),
                salario,
                mesReferencia.atDay(1),
                lancamento);
        return lancamento;
    }
}
