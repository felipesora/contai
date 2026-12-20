package br.com.contai.api.cartao;

import static br.com.contai.api.support.ApiFinanceira.cartaoJson;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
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
 * Cadastro de cartões com o filtro de segurança real (issue #174, ADR 0027). Mesma configuração dos outros testes de
 * integração, então o Spring reaproveita o contexto e o banco. O relógio é o real: os casos que dependem de hoje ficam
 * no teste dos casos de uso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CartoesIntegracaoTest {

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
    UUID conta;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        conta = api.conta(usuario, "100.00");
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    // ---------- criar e editar ----------

    @Test
    void criaCartaoComLimite() {
        String json = """
                {"nome":"Nubank","contaId":"%s","limite":"5000","fechamento":{"tipo":"DIA_FIXO","numero":5},
                 "vencimento":{"tipo":"ULTIMO_DIA"}}""".formatted(conta);

        MvcTestResult criado = api.criarCartao(usuario, json);

        assertThat(criado).hasStatus(201);
        var corpo = assertThat(criado).bodyJson();
        corpo.extractingPath("$.nome").isEqualTo("Nubank");
        corpo.extractingPath("$.arquivado").isEqualTo(false);
        corpo.extractingPath("$.fechamento.tipo").isEqualTo("DIA_FIXO");
        corpo.extractingPath("$.fechamento.numero").isEqualTo(5);
        corpo.extractingPath("$.vencimento.tipo").isEqualTo("ULTIMO_DIA");
        corpo.extractingPath("$.vencimento.numero").isNull();
        corpo.extractingPath("$.conta.id").isEqualTo(conta.toString());
        corpo.extractingPath("$.conta.arquivada").isEqualTo(false);
        corpo.extractingPath("$.limite").isEqualTo("5000.00");
    }

    @Test
    void editaTudoEAListaMostraOQueFoiGravado() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        UUID outraConta = api.conta(usuario, "10.00");
        String json = """
                {"nome":"Roxinho","contaId":"%s","limite":"800.50","fechamento":{"tipo":"DIA_UTIL","numero":5},
                 "vencimento":{"tipo":"DIA_UTIL","numero":10}}""".formatted(outraConta);

        assertThat(api.editarCartao(usuario, cartao, json)).hasStatusOk();

        var lista = assertThat(api.listarCartoes(usuario)).hasStatusOk().bodyJson();
        lista.extractingPath("$[0].id").isEqualTo(cartao.toString());
        lista.extractingPath("$[0].nome").isEqualTo("Roxinho");
        lista.extractingPath("$[0].fechamento.tipo").isEqualTo("DIA_UTIL");
        lista.extractingPath("$[0].vencimento.numero").isEqualTo(10);
        lista.extractingPath("$[0].conta.id").isEqualTo(outraConta.toString());
        lista.extractingPath("$[0].limite").isEqualTo("800.50");
    }

    @Test
    void editarSemLimiteTiraOLimite() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        jdbc.update("UPDATE cartao SET limite = 5000 WHERE id = ?", cartao);

        MvcTestResult editado = api.editarCartao(usuario, cartao, cartaoJson("Nubank", conta));

        assertThat(editado).hasStatusOk().bodyJson().extractingPath("$.limite").isNull();
    }

    @Test
    void primeiraFaturaNaoMudaAoEditar() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        jdbc.update("UPDATE cartao SET primeira_fatura = DATE '2020-03-01' WHERE id = ?", cartao);

        MvcTestResult editado = api.editarCartao(usuario, cartao, cartaoJson("Roxinho", conta));

        assertThat(editado).hasStatusOk();

        String sql = "SELECT primeira_fatura::text FROM cartao WHERE id = ?";
        assertThat(jdbc.queryForObject(sql, String.class, cartao)).isEqualTo("2020-03-01");
    }

    @Test
    void recusaRegrasMisturadas() {
        String json = """
                {"nome":"Nubank","contaId":"%s","fechamento":{"tipo":"DIA_UTIL","numero":5},
                 "vencimento":{"tipo":"DIA_FIXO","numero":10}}""".formatted(conta);

        assertThat(api.criarCartao(usuario, json)).hasStatus(422);
    }

    @Test
    void recusaRegrasIguais() {
        String json = """
                {"nome":"Nubank","contaId":"%s","fechamento":{"tipo":"DIA_FIXO","numero":10},
                 "vencimento":{"tipo":"DIA_FIXO","numero":10}}""".formatted(conta);

        String mensagem = "O fechamento e o vencimento não podem ser no mesmo dia.";
        regraDeNegocio(api.criarCartao(usuario, json), mensagem);
    }

    @Test
    void semNomeOuSemVencimentoE400() {
        String semVencimento = """
                {"nome":"Nubank","contaId":"%s","fechamento":{"tipo":"DIA_FIXO","numero":5}}""".formatted(conta);

        assertThat(api.criarCartao(usuario, cartaoJson("", conta))).hasStatus(400);
        assertThat(api.criarCartao(usuario, semVencimento)).hasStatus(400);
    }

    // ---------- listar, arquivar e excluir ----------

    @Test
    void listaPorNomeEOsArquivadosAParte() {
        UUID nubank = api.cartao(usuario, "Nubank", conta);
        UUID inter = api.cartao(usuario, "Inter", conta);
        UUID antigo = api.cartao(usuario, "Antigo", conta);
        assertThat(api.arquivarCartao(usuario, antigo)).hasStatus(204);

        var ativos = assertThat(api.listarCartoes(usuario)).bodyJson();
        ativos.extractingPath("$[*].id").asArray().containsExactly(inter.toString(), nubank.toString());
        var arquivados = assertThat(api.listarCartoesArquivados(usuario)).bodyJson();
        arquivados.extractingPath("$[*].id").asArray().containsExactly(antigo.toString());

        assertThat(api.desarquivarCartao(usuario, antigo)).hasStatus(204);
        regraDeNegocio(api.desarquivarCartao(usuario, antigo), "O cartão já está ativo.");
    }

    @Test
    void excluiCartaoSemUsoComAsFaturasDele() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        jdbc.update("""
                INSERT INTO fatura (user_id, cartao_id, mes_referencia)
                SELECT user_id, id, primeira_fatura FROM cartao WHERE id = ?
                """, cartao);

        assertThat(api.excluirCartao(usuario, cartao)).hasStatus(204);
        assertThat(api.excluirCartao(usuario, cartao)).hasStatus(404);
    }

    @Test
    void naoExcluiCartaoComCompras() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        jdbc.update("""
                INSERT INTO compra (user_id, cartao_id, tipo, valor, parcelas, data, primeira_fatura, ultima_fatura)
                SELECT user_id, id, 'COMPRA', -10, 1, primeira_fatura, primeira_fatura, primeira_fatura
                FROM cartao WHERE id = ?
                """, cartao);

        String mensagem = "O cartão tem compras e não pode ser excluído: arquive o cartão.";
        regraDeNegocio(api.excluirCartao(usuario, cartao), mensagem);
    }

    @Test
    void naoExcluiCartaoUsadoPorRecorrencia() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        jdbc.update("""
                INSERT INTO recorrencia (user_id, cartao_id, nome, tipo, valor, frequencia, regra_tipo, inicio)
                SELECT user_id, id, 'Netflix', 'DESPESA', -40, 'MENSAL', 'ULTIMO_DIA', primeira_fatura
                FROM cartao WHERE id = ?
                """, cartao);

        String mensagem = "O cartão é usado por uma recorrência e não pode ser excluído: arquive o cartão.";
        regraDeNegocio(api.excluirCartao(usuario, cartao), mensagem);
    }

    @Test
    void naoExcluiContaUsadaPorCartaoArquivado() {
        UUID cartao = api.cartao(usuario, "Nubank", conta);
        assertThat(api.arquivarCartao(usuario, cartao)).hasStatus(204);

        String mensagem = "A conta é usada por um cartão e não pode ser excluída: arquive a conta.";
        regraDeNegocio(api.excluirConta(usuario, conta), mensagem);
    }

    // ---------- datas ----------

    @Test
    void datasTerminamNaFaturaAberta() {
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(10), RegraDeData.diaFixo(17));
        CicloDoCartao ciclo = CicloDoCartao.semAjustes(regras);
        List<YearMonth> meses = ciclo.faturasAVencer(calendario.hoje());
        DatasDaFatura aberta = ciclo.datasDe(meses.getLast());
        String parametros = "fechamentoTipo=DIA_FIXO&fechamentoNumero=10&vencimentoTipo=DIA_FIXO&vencimentoNumero=17";

        MvcTestResult resultado = api.datasDoCartao(usuario, parametros);

        var json = assertThat(resultado).hasStatusOk().bodyJson();
        json.extractingPath("$[*].mesReferencia").asArray().hasSize(meses.size());
        String ultima = "$[" + (meses.size() - 1) + "]";
        json.extractingPath(ultima + ".mesReferencia").isEqualTo(meses.getLast().toString());
        json.extractingPath(ultima + ".fechamento")
                .isEqualTo(aberta.fechamento().toString());
        json.extractingPath(ultima + ".vencimento")
                .isEqualTo(aberta.vencimento().toString());
        json.extractingPath(ultima + ".situacao").isEqualTo("ABERTA");
    }

    @Test
    void datasComRegraInvalidaOuFaltandoE422() {
        String misturadas = "fechamentoTipo=DIA_UTIL&fechamentoNumero=5&vencimentoTipo=ULTIMO_DIA";

        assertThat(api.datasDoCartao(usuario, misturadas)).hasStatus(422);
        assertThat(api.datasDoCartao(usuario, "fechamentoTipo=ULTIMO_DIA")).hasStatus(422);
    }
}
