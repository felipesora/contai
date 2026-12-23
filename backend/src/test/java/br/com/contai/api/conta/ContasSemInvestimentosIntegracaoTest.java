package br.com.contai.api.conta;

import static br.com.contai.api.support.ApiFinanceira.ler;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Os produtos não existem em {@code /api/contas} nem em {@code /api/transferencias} (ADR 0030). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ContasSemInvestimentosIntegracaoTest {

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
    UUID nubank;
    UUID cdb;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mes = YearMonth.from(hoje);
        nubank = api.conta(a, "1000.00");
        cdb = api.contaDeInvestimento(a, "CDB", "500.00");
    }

    private static void naoEncontrada(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404);
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo("Conta não encontrada.");
    }

    private static void recusada(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Para aplicar, resgatar ou mudar uma dessas, use a tela Investimentos.");
    }

    private String valorAtual(UUID produto) {
        return ler(api.detalharInvestimento(a, produto), "$.valorAtual");
    }

    // ---------- /api/contas ----------

    @Test
    void asListasNaoTemProdutosNemOCampoProduto() {
        UUID antigo = api.contaDeInvestimento(a, "Tesouro", "1.00");
        api.arquivarInvestimento(a, antigo);

        MvcTestResult ativas = api.listarContas(a);

        assertThat(ativas).bodyJson().extractingPath("$[*].id").isEqualTo(List.of(nubank.toString()));
        assertThat(ativas).bodyJson().doesNotHavePath("$[0].produto");
        assertThat(api.listarContasArquivadas(a)).bodyJson().isEqualTo("[]");
    }

    @Test
    void naoCriaContaDeInvestimento() {
        MvcTestResult resultado = mvc.post()
                .uri("/api/contas")
                .with(csrf())
                .cookie(a.sessao().access())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"CDB","tipo":"INVESTIMENTO","saldoDeHoje":"10.00"}""")
                .exchange();

        assertThat(resultado).hasStatus(422);
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Cadastre investimentos na tela Investimentos.");
    }

    @Test
    void emCadaRotaOIdDeUmProdutoE404ENadaMuda() {
        naoEncontrada(api.editarConta(a, cdb, "Outro nome"));
        naoEncontrada(api.corrigirSaldo(a, cdb, "1.00"));
        naoEncontrada(api.lancamentosDeHoje(a, cdb));
        naoEncontrada(api.arquivarConta(a, cdb));
        naoEncontrada(api.excluirConta(a, cdb));

        MvcTestResult produto = api.detalharInvestimento(a, cdb);
        assertThat(ler(produto, "$.nome")).isEqualTo("CDB");
        assertThat(ler(produto, "$.valorAtual")).isEqualTo("500.00");
        assertThat(produto).bodyJson().extractingPath("$.arquivado").isEqualTo(false);

        api.arquivarInvestimento(a, cdb);
        naoEncontrada(api.desarquivarConta(a, cdb));
        assertThat(api.detalharInvestimento(a, cdb))
                .bodyJson()
                .extractingPath("$.arquivado")
                .isEqualTo(true);
    }

    // ---------- /api/transferencias ----------

    @Test
    void transferenciaComProdutoERecusadaNosDoisSentidos() {
        recusada(api.criarTransferencia(a, nubank, cdb, "50.00", hoje));
        recusada(api.criarTransferencia(a, cdb, nubank, "50.00", hoje));

        assertThat(api.saldoAtual(a, nubank)).isEqualTo("1000.00");
        assertThat(valorAtual(cdb)).isEqualTo("500.00");
    }

    @Test
    void aplicacaoSoSeEditaEExcluiEmInvestimentos() {
        UUID aplicacao = api.aplicar(a, nubank, cdb, "50.00", hoje);

        recusada(api.editarTransferencia(a, aplicacao, "60.00", hoje));
        recusada(api.excluirTransferencia(a, aplicacao));
        assertThat(valorAtual(cdb)).isEqualTo("550.00");

        String caminho = "/" + cdb + "/movimentacoes/" + aplicacao;
        assertThat(api.escreverInvestimento(a, HttpMethod.PUT, caminho, """
                {"valor":"60.00","data":"%s"}""".formatted(hoje)))
                .hasStatusOk();
        assertThat(valorAtual(cdb)).isEqualTo("560.00");
        assertThat(api.escreverInvestimento(a, HttpMethod.DELETE, caminho, null))
                .hasStatus2xxSuccessful();
        assertThat(valorAtual(cdb)).isEqualTo("500.00");
    }

    /** Com um produto próprio do outro lado, a conta alheia continua 404: o 422 diria que ela existe. */
    @Test
    void contaOuTransferenciaDeOutroUsuarioE404AntesDe422() {
        UUID contaDeB = api.conta(b, "100.00");
        UUID cdbDeB = api.contaDeInvestimento(b, "CDB de B", "100.00");
        UUID aplicacaoDeB = api.aplicar(b, contaDeB, cdbDeB, "10.00", hoje);

        naoEncontrada(api.criarTransferencia(a, cdb, contaDeB, "50.00", hoje));
        naoEncontrada(api.criarTransferencia(a, contaDeB, cdb, "50.00", hoje));
        naoEncontrada(api.criarTransferencia(a, nubank, cdbDeB, "50.00", hoje));
        assertThat(api.editarTransferencia(a, aplicacaoDeB, "60.00", hoje)).hasStatus(404);
        assertThat(api.excluirTransferencia(a, aplicacaoDeB)).hasStatus(404);
        naoEncontrada(api.editarConta(a, cdbDeB, "Invasão"));
        assertThat(ler(api.detalharInvestimento(b, cdbDeB), "$.valorAtual")).isEqualTo("110.00");
    }

    // ---------- natureza ----------

    @Test
    void oExtratoDizANaturezaEOProdutoMesmoArquivado() {
        UUID inter = api.conta(a, "0.00");
        api.aplicar(a, nubank, cdb, "50.00", hoje);
        api.resgatar(a, cdb, nubank, "20.00", hoje);
        api.transferencia(a, nubank, inter, "5.00", hoje);
        api.arquivarInvestimento(a, cdb);

        MvcTestResult extrato = api.listarLancamentos(a, nubank, mes);

        // A primeira linha é o saldo inicial
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[*].natureza")
                .asArray()
                .containsExactly(null, "INVESTIMENTO", "RESGATE", null);
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[*].produtoId")
                .asArray()
                .containsExactly(null, cdb.toString(), cdb.toString(), null);
    }

    @Test
    void osLancamentosDoMesDizemANaturezaNosQuatroSentidosComArquivadas() {
        UUID inter = api.conta(a, "100.00");
        UUID umProduto = api.conta(a, "100.00");
        UUID outroProduto = api.conta(a, "0.00");
        api.aplicar(a, nubank, cdb, "50.00", hoje);
        api.resgatar(a, cdb, inter, "20.00", hoje);
        api.transferencia(a, nubank, inter, "5.00", hoje);
        api.transferencia(a, umProduto, outroProduto, "7.00", hoje);
        api.despesa(a, umProduto, hoje);
        // De antes da ADR 0030: a API não cria mais nenhuma das duas
        jdbc.update(
                "UPDATE conta SET tipo = 'INVESTIMENTO', produto = 'CDB' WHERE id IN (?, ?)", umProduto, outroProduto);
        api.arquivarInvestimento(a, cdb);
        assertThat(api.arquivarConta(a, inter)).hasStatus(204);

        MvcTestResult doMes = api.lancamentosDoMes(a, mes);

        assertThat(doMes)
                .bodyJson()
                .extractingPath("$[*].tipo")
                .asArray()
                .containsExactly("DESPESA", "TRANSFERENCIA", "TRANSFERENCIA", "TRANSFERENCIA", "TRANSFERENCIA");
        assertThat(doMes)
                .bodyJson()
                .extractingPath("$[*].natureza")
                .asArray()
                .containsExactly(null, null, null, "RESGATE", "INVESTIMENTO");
        assertThat(doMes)
                .bodyJson()
                .extractingPath("$[*].produtoId")
                .asArray()
                .containsExactly(umProduto.toString(), outroProduto.toString(), null, cdb.toString(), cdb.toString());
    }
}
