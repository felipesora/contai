package br.com.contai.api.lancamento;

import static br.com.contai.api.support.ApiFinanceira.corpo;
import static br.com.contai.api.support.ApiFinanceira.ler;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * {@code GET /api/lancamentos/do-mes} (issue #135). Mesma configuração dos outros testes de API, para reaproveitar o
 * contexto e o banco. As datas são relativas a hoje, no fuso do {@link Calendario}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class LancamentosDoMesIntegracaoTest {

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
    YearMonth mes;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
        mes = YearMonth.from(hoje);
    }

    private UUID conta(String nome, String saldoDeHoje) {
        MvcTestResult resultado = api.criarConta(usuario, nome, saldoDeHoje);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    private UUID linhaDeSaida(UUID transferenciaId) {
        return jdbc.queryForObject(
                "SELECT id FROM lancamento WHERE transferencia_id = ? AND valor < 0", UUID.class, transferenciaId);
    }

    @Test
    void mesComTodosOsTipos() {
        UUID nubank = conta("Nubank", "1000.00");
        UUID antiga = conta("Antiga", "500.00");
        UUID tesouro = api.contaDeInvestimento(usuario, "Tesouro", "1.00");
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");
        UUID salario = api.categoriaChamada(usuario, "Salário", "RECEITA");

        UUID receita = api.lancamento(usuario, nubank, "RECEITA", "4000.00", hoje, salario);
        UUID despesa = api.lancamento(usuario, nubank, "DESPESA", "-50.00", hoje, mercado);
        UUID transferenciaId = api.aplicar(usuario, nubank, tesouro, "500.00", hoje);
        UUID saida = linhaDeSaida(transferenciaId);
        UUID daAntiga = api.lancamento(usuario, antiga, "DESPESA", "-25.00", hoje, null);
        assertThat(api.arquivarConta(usuario, antiga)).hasStatus(204);
        api.lancamento(usuario, nubank, "DESPESA", "-99.00", mes.minusMonths(1).atDay(1), mercado);

        MvcTestResult resultado = api.lancamentosDoMes(usuario, mes);

        assertThat(resultado).hasStatusOk();
        // Mesma data: do criado por último para o primeiro. Sem saldo inicial e sem o mês anterior
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$[*].id")
                .asArray()
                .containsExactly(daAntiga.toString(), saida.toString(), despesa.toString(), receita.toString());

        Map<String, Object> esperada = new LinkedHashMap<>();
        esperada.put("id", saida.toString());
        esperada.put("transferenciaId", transferenciaId.toString());
        esperada.put("tipo", "TRANSFERENCIA");
        esperada.put("natureza", "INVESTIMENTO");
        esperada.put("produtoId", tesouro.toString());
        esperada.put("incluidoNoSaldoDaConta", false);
        esperada.put("valor", "500.00");
        esperada.put("data", hoje.toString());
        esperada.put("descricao", "Reserva");
        esperada.put("conta", Map.of("id", nubank.toString(), "nome", "Nubank", "arquivada", false));
        esperada.put("contaDestino", Map.of("id", tesouro.toString(), "nome", "Tesouro", "arquivada", false));
        esperada.put("categoria", null);
        assertThat(resultado).bodyJson().extractingPath("$[1]").isEqualTo(esperada);

        assertThat(resultado).bodyJson().extractingPath("$[2].valor").isEqualTo("-50.00");
        assertThat(resultado).bodyJson().extractingPath("$[2].categoria.nome").isEqualTo("Mercado");
        assertThat(resultado).bodyJson().extractingPath("$[2].contaDestino").isNull();
        assertThat(resultado).bodyJson().extractingPath("$[2].transferenciaId").isNull();
        assertThat(resultado).bodyJson().extractingPath("$[2].natureza").isNull();
        assertThat(resultado).bodyJson().extractingPath("$[3].valor").isEqualTo("4000.00");
        assertThat(resultado).bodyJson().extractingPath("$[3].categoria.nome").isEqualTo("Salário");
        assertThat(resultado).bodyJson().extractingPath("$[0].conta.arquivada").isEqualTo(true);
        assertThat(resultado).bodyJson().extractingPath("$[0].categoria").isNull();
    }

    /** O "Pronto quando" da issue: receitas e despesas da rota somam o mesmo que os totais por categoria. */
    @Test
    void somaDasReceitasEDespesasEIgualASomaDosTotaisDoMes() {
        UUID nubank = conta("Nubank", "1000.00");
        UUID inter = conta("Inter", "0.00");
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");
        api.lancamento(usuario, nubank, "RECEITA", "4000.00", hoje, null);
        api.lancamento(usuario, nubank, "DESPESA", "-300.00", hoje, mercado);
        api.lancamento(usuario, inter, "DESPESA", "-80.00", hoje, null);
        api.transferencia(usuario, nubank, inter, "200.00", hoje);
        assertThat(api.arquivarConta(usuario, inter)).hasStatus(204);

        MvcTestResult doMes = api.lancamentosDoMes(usuario, mes);
        MvcTestResult totais = api.totaisDoMes(usuario, mes);

        List<String> valores = JsonPath.read(corpo(doMes), "$[?(@.tipo != 'TRANSFERENCIA')].valor");
        List<String> somasPorCategoria = JsonPath.read(corpo(totais), "$[*].total");
        assertThat(soma(valores)).isEqualByComparingTo("3620.00").isEqualByComparingTo(soma(somasPorCategoria));
    }

    private static BigDecimal soma(List<String> valores) {
        return valores.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test
    void mesVazio() {
        conta("Nubank", "1000.00");

        assertThat(api.lancamentosDoMes(usuario, mes)).hasStatusOk().bodyJson().isEqualTo("[]");
    }

    @Test
    void semMesEMesInvalidoSaoRequisicaoInvalida() {
        assertThat(mvc.get()
                        .uri("/api/lancamentos/do-mes")
                        .cookie(usuario.sessao().access()))
                .hasStatus(400);
        assertThat(mvc.get()
                        .uri("/api/lancamentos/do-mes?mes=dezembro")
                        .cookie(usuario.sessao().access()))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("REQUISICAO_INVALIDA");
        assertThat(mvc.get()
                        .uri("/api/lancamentos/do-mes?mes=2026-13")
                        .cookie(usuario.sessao().access()))
                .hasStatus(400);
    }

    @Test
    void semSessaoNaoAcessa() {
        assertThat(mvc.get().uri("/api/lancamentos/do-mes?mes={mes}", mes)).hasStatus(401);
    }
}
