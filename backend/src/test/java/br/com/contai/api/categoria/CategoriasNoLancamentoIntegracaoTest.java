package br.com.contai.api.categoria;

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
import java.util.List;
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
 * Categoria no lançamento, total do mês e exclusão de categoria pela API (ADR 0024, issue #126). Mesma configuração
 * dos outros testes de API, para reaproveitar o contexto e o banco. As datas são relativas a hoje, no fuso do
 * {@link Calendario}; o usuário aprovado já tem a lista inicial (#125).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CategoriasNoLancamentoIntegracaoTest {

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
    UsuarioLogado usuario;
    LocalDate hoje;
    YearMonth mes;
    UUID mercado;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
        mes = YearMonth.from(hoje);
        mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");
    }

    private static String nomeDaCategoria(MvcTestResult extrato, UUID lancamento) {
        List<Object> categorias = JsonPath.read(corpo(extrato), "$[?(@.id == '%s')].categoria".formatted(lancamento));
        assertThat(categorias).hasSize(1);
        Object categoria = categorias.getFirst();
        return categoria == null ? null : JsonPath.read(categoria, "$.nome");
    }

    // ---------- lançamento com categoria ----------

    @Test
    void lancaComCategoriaTrocaETira() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID lazer = api.categoriaChamada(usuario, "Lazer", "DESPESA");

        MvcTestResult criado = api.criarLancamento(usuario, conta, "DESPESA", "-50.00", hoje, "Feira", mercado);
        assertThat(criado).hasStatus(201);
        assertThat(criado).bodyJson().extractingPath("$.categoria.id").isEqualTo(mercado.toString());
        assertThat(criado).bodyJson().extractingPath("$.categoria.nome").isEqualTo("Mercado");
        UUID despesa = UUID.fromString(ler(criado, "$.id"));

        assertThat(api.editarLancamento(usuario, despesa, "-50.00", hoje, lazer))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.categoria.nome")
                .isEqualTo("Lazer");

        assertThat(api.editarLancamento(usuario, despesa, "-50.00", hoje, null))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.categoria")
                .isNull();
    }

    @Test
    void categoriaDeReceitaEmDespesaE422() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID salario = api.categoriaChamada(usuario, "Salário", "RECEITA");

        MvcTestResult resultado = api.criarLancamento(usuario, conta, "DESPESA", "-50.00", hoje, "Feira", salario);

        assertThat(resultado).hasStatus(422);
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("A categoria Salário é de receita, e este lançamento é uma despesa.");
    }

    @Test
    void categoriaArquivadaNaoEEscolhidaMasFicaNoLancamentoQueJaUsa() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);
        assertThat(api.arquivarCategoria(usuario, mercado)).hasStatus(204);

        assertThat(api.criarLancamento(usuario, conta, "DESPESA", "-10.00", hoje, "Nova", mercado))
                .hasStatus(422);
        assertThat(api.editarLancamento(usuario, despesa, "-60.00", hoje, mercado))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.categoria.nome")
                .isEqualTo("Mercado");
    }

    // ---------- extrato ----------

    @Test
    void extratoTrazCategoriaAtivaArquivadaESemCategoriaETransferenciaESaldoInicialSemCategoria() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID reserva = api.conta(usuario, "0.00");
        UUID antiga = api.categoria(usuario, "Antiga", "DESPESA");
        UUID comMercado = api.lancamento(usuario, conta, "DESPESA", "-10.00", hoje, mercado);
        UUID comAntiga = api.lancamento(usuario, conta, "DESPESA", "-20.00", hoje, antiga);
        UUID semCategoria = api.lancamento(usuario, conta, "DESPESA", "-30.00", hoje, null);
        assertThat(api.arquivarCategoria(usuario, antiga)).hasStatus(204);
        api.transferencia(usuario, conta, reserva, "100.00", hoje);

        MvcTestResult extrato = api.listarLancamentos(usuario, conta, mes);

        assertThat(extrato).hasStatusOk();
        assertThat(nomeDaCategoria(extrato, comMercado)).isEqualTo("Mercado");
        assertThat(nomeDaCategoria(extrato, comAntiga)).isEqualTo("Antiga");
        assertThat(nomeDaCategoria(extrato, semCategoria)).isNull();
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'TRANSFERENCIA' || @.tipo == 'SALDO_INICIAL')].categoria")
                .asArray()
                .hasSize(2)
                .containsOnlyNulls();
    }

    // ---------- trocar só a categoria (#136) ----------

    private String totalDaCategoria(String nome) {
        List<String> totais = JsonPath.read(
                corpo(api.totaisDoMes(usuario, mes)), "$[?(@.categoria.nome == '%s')].total".formatted(nome));
        return totais.isEmpty() ? null : totais.getFirst();
    }

    private String totalSemCategoria() {
        List<String> totais = JsonPath.read(
                corpo(api.totaisDoMes(usuario, mes)), "$[?(@.categoria == null && @.tipo == 'DESPESA')].total");
        return totais.isEmpty() ? null : totais.getFirst();
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    @Test
    void trocaETiraACategoriaSemEnviarOsOutrosCampos() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID lazer = api.categoriaChamada(usuario, "Lazer", "DESPESA");
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("950.00");

        MvcTestResult trocado = api.trocarCategoria(usuario, despesa, lazer);

        assertThat(trocado).hasStatusOk();
        assertThat(trocado).bodyJson().extractingPath("$.id").isEqualTo(despesa.toString());
        assertThat(trocado).bodyJson().extractingPath("$.categoria.id").isEqualTo(lazer.toString());
        assertThat(trocado).bodyJson().extractingPath("$.categoria.nome").isEqualTo("Lazer");
        assertThat(trocado).bodyJson().extractingPath("$.valor").isEqualTo("-50.00");
        assertThat(trocado).bodyJson().extractingPath("$.data").isEqualTo(hoje.toString());
        assertThat(trocado).bodyJson().extractingPath("$.descricao").isEqualTo("Teste");
        assertThat(trocado)
                .bodyJson()
                .extractingPath("$.incluidoNoSaldoInicial")
                .isEqualTo(false);
        assertThat(nomeDaCategoria(api.listarLancamentos(usuario, conta, mes), despesa))
                .isEqualTo("Lazer");
        assertThat(totalDaCategoria("Lazer")).isEqualTo("-50.00");
        assertThat(totalDaCategoria("Mercado")).isNull();
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("950.00");

        MvcTestResult tirado = api.trocarCategoria(usuario, despesa, (UUID) null);

        assertThat(tirado)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.categoria")
                .isNull();
        assertThat(tirado).bodyJson().extractingPath("$.valor").isEqualTo("-50.00");
        assertThat(nomeDaCategoria(api.listarLancamentos(usuario, conta, mes), despesa))
                .isNull();
        assertThat(totalDaCategoria("Lazer")).isNull();
        assertThat(totalSemCategoria()).isEqualTo("-50.00");
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("950.00");
    }

    @Test
    void categoriaAusenteNoCorpoDeixaSemCategoria() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);

        assertThat(api.trocarCategoria(usuario, despesa, "{}"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.categoria")
                .isNull();
    }

    @Test
    void trocarCategoriaRecusaTransferenciaSaldoInicialTipoDiferenteArquivadaEContaArquivada() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID reserva = api.conta(usuario, "0.00");
        UUID salario = api.categoriaChamada(usuario, "Salário", "RECEITA");
        UUID antiga = api.categoria(usuario, "Antiga", "DESPESA");
        assertThat(api.arquivarCategoria(usuario, antiga)).hasStatus(204);
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);
        MvcTestResult transferencia = api.criarTransferencia(usuario, conta, reserva, "100.00", hoje);
        assertThat(transferencia).hasStatus(201);
        UUID saida = UUID.fromString(ler(transferencia, "$.saida.id"));
        List<String> saldosIniciais =
                JsonPath.read(corpo(api.listarLancamentos(usuario, conta, mes)), "$[?(@.tipo == 'SALDO_INICIAL')].id");
        UUID saldoInicial = UUID.fromString(saldosIniciais.getFirst());

        regraDeNegocio(
                api.trocarCategoria(usuario, saida, mercado), "Transferência e saldo inicial não têm categoria.");
        regraDeNegocio(
                api.trocarCategoria(usuario, saida, (UUID) null), "Transferência e saldo inicial não têm categoria.");
        regraDeNegocio(
                api.trocarCategoria(usuario, saldoInicial, (UUID) null),
                "Transferência e saldo inicial não têm categoria.");
        regraDeNegocio(
                api.trocarCategoria(usuario, despesa, salario),
                "A categoria Salário é de receita, e este lançamento é uma despesa.");
        regraDeNegocio(
                api.trocarCategoria(usuario, despesa, antiga),
                "A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);
        regraDeNegocio(api.trocarCategoria(usuario, despesa, (UUID) null), "A conta está arquivada.");

        assertThat(nomeDaCategoria(api.listarLancamentos(usuario, conta, mes), despesa))
                .isEqualTo("Mercado");
    }

    @Test
    void trocarCategoriaInexistenteE404() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);

        assertThat(api.trocarCategoria(usuario, despesa, UUID.randomUUID())).hasStatus(404);
        assertThat(api.trocarCategoria(usuario, UUID.randomUUID(), mercado)).hasStatus(404);
    }

    @Test
    void trocarCategoriaSemCsrfERecusado() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID despesa = api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);

        assertThat(api.trocarCategoriaSemCsrf(usuario, despesa, null))
                .hasStatus(403)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("ACESSO_NEGADO");

        assertThat(nomeDaCategoria(api.listarLancamentos(usuario, conta, mes), despesa))
                .isEqualTo("Mercado");
    }

    // ---------- totais do mês ----------

    @Test
    void somaDosTotaisEIgualASomaDasReceitasEDespesasDoMes() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID reserva = api.conta(usuario, "0.00");
        UUID antiga = api.conta(usuario, "500.00");
        UUID salario = api.categoriaChamada(usuario, "Salário", "RECEITA");
        UUID lazer = api.categoriaChamada(usuario, "Lazer", "DESPESA");

        // Do mês: 4000 − 300 − 50 − 80 − 25 = 3545
        api.lancamento(usuario, conta, "RECEITA", "4000.00", hoje, salario);
        api.lancamento(usuario, conta, "DESPESA", "-300.00", hoje, mercado);
        api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);
        api.lancamento(usuario, conta, "DESPESA", "-80.00", hoje, null);
        api.lancamento(usuario, antiga, "DESPESA", "-25.00", hoje, lazer);
        assertThat(api.arquivarConta(usuario, antiga)).hasStatus(204);
        // Fora do total: transferência, outro mês e os saldos iniciais
        api.transferencia(usuario, conta, reserva, "200.00", hoje);
        api.lancamento(usuario, conta, "DESPESA", "-99.00", mes.minusMonths(1).atDay(1), mercado);

        MvcTestResult totais = api.totaisDoMes(usuario, mes);

        assertThat(totais).hasStatusOk();
        List<String> valores = JsonPath.read(corpo(totais), "$[*].total");
        assertThat(valores.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("3545.00");
        assertThat(totais)
                .bodyJson()
                .extractingPath("$[?(@.categoria.nome == 'Mercado')].total")
                .asArray()
                .containsExactly("-350.00");
        assertThat(totais)
                .bodyJson()
                .extractingPath("$[?(@.categoria == null)]")
                .asArray()
                .hasSize(1);
        assertThat(totais)
                .bodyJson()
                .extractingPath("$[?(@.categoria == null)].tipo")
                .asArray()
                .containsExactly("DESPESA");
        assertThat(totais)
                .bodyJson()
                .extractingPath("$[?(@.categoria.nome == 'Moradia')]")
                .asArray()
                .isEmpty();
    }

    @Test
    void mesSemLancamentosNaoTemTotais() {
        assertThat(api.totaisDoMes(usuario, mes)).hasStatusOk().bodyJson().isEqualTo("[]");
    }

    // ---------- excluir ----------

    @Test
    void excluirCategoriaEmUsoE422() {
        UUID conta = api.conta(usuario, "1000.00");
        api.lancamento(usuario, conta, "DESPESA", "-50.00", hoje, mercado);

        MvcTestResult resultado = api.excluirCategoria(usuario, mercado);

        assertThat(resultado).hasStatus(422);
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("A categoria tem lançamentos. Arquive-a para tirar das opções.");
        assertThat(api.listarCategorias(usuario))
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(mercado))
                .asArray()
                .hasSize(1);
    }

    @Test
    void excluirCategoriaSemUsoE204() {
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");

        assertThat(api.excluirCategoria(usuario, pets)).hasStatus(204);

        assertThat(api.listarCategorias(usuario))
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(pets))
                .asArray()
                .isEmpty();
    }
}
