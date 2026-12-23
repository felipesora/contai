package br.com.contai.api.cartao;

import static br.com.contai.api.support.ApiFinanceira.cartaoJson;
import static br.com.contai.api.support.ApiFinanceira.compraJson;
import static br.com.contai.api.support.ApiFinanceira.emAndamentoJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Compras no cartão com o filtro de segurança real (issue #175, ADR 0027). O relógio é o real: as faturas esperadas
 * saem do {@link CicloDoCartao}, e os casos que dependem de um dia certo ficam no teste dos casos de uso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ComprasIntegracaoTest {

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

    @Autowired
    CartaoRepository cartaoRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    ApiFinanceira api;
    UsuarioLogado usuario;
    UUID conta;
    UUID cartao;
    LocalDate hoje;
    YearMonth aberta;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        conta = api.conta(usuario, "100.00");
        cartao = api.cartao(usuario, "Nubank", conta);
        hoje = calendario.hoje();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        aberta = CicloDoCartao.semAjustes(regras).faturaDe(hoje);
    }

    private static void regraDeNegocio(MvcTestResult resultado, String trecho) {
        assertThat(resultado).hasStatus(422);
        assertThat(ApiFinanceira.ler(resultado, "$.mensagem")).contains(trecho);
    }

    /** Direto no banco, porque a API só paga fatura fechada. */
    private void pagar(YearMonth mes) {
        pagar(cartao, mes);
    }

    private void pagar(UUID cartao, YearMonth mes) {
        UUID pagamento = jdbc.queryForObject("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data)
                SELECT user_id, conta_id, 'PAGAMENTO_FATURA', -300, CURRENT_DATE FROM cartao WHERE id = ?
                RETURNING id
                """, UUID.class, cartao);
        jdbc.update("""
                INSERT INTO fatura (user_id, cartao_id, mes_referencia, lancamento_id)
                SELECT user_id, id, ?, ? FROM cartao WHERE id = ?
                """, mes.atDay(1), pagamento, cartao);
    }

    private String coluna(String coluna, UUID compra) {
        return jdbc.queryForObject("SELECT " + coluna + "::text FROM compra WHERE id = ?", String.class, compra);
    }

    private String primeiraFaturaDoCartao() {
        return jdbc.queryForObject("SELECT primeira_fatura::text FROM cartao WHERE id = ?", String.class, cartao);
    }

    // ---------- criar, editar e excluir ----------

    @Test
    void criaCompraParceladaSemMexerNoSaldo() {
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");

        MvcTestResult criada = api.criarCompra(usuario, cartao, compraJson(3, hoje, mercado));

        assertThat(criada).hasStatus(201);
        var json = assertThat(criada).bodyJson();
        json.extractingPath("$.cartaoId").isEqualTo(cartao.toString());
        json.extractingPath("$.tipo").isEqualTo("COMPRA");
        json.extractingPath("$.valor").isEqualTo("-300.00");
        json.extractingPath("$.parcelas").isEqualTo(3);
        json.extractingPath("$.data").isEqualTo(hoje.toString());
        json.extractingPath("$.descricao").isEqualTo("Tênis");
        json.extractingPath("$.categoria.nome").isEqualTo("Mercado");
        json.extractingPath("$.primeiraFatura").isEqualTo(aberta.toString());
        json.extractingPath("$.ultimaFatura").isEqualTo(aberta.plusMonths(2).toString());
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("100.00");
    }

    @Test
    void editaEGravaAUltimaFatura() {
        UUID compra = api.compra(usuario, cartao, 1, hoje);
        YearMonth seguinte = aberta.plusMonths(1);
        String json = """
                {"valor":"-50.00","parcelas":2,"data":"%s","mesFatura":"%s"}""".formatted(hoje, seguinte);

        assertThat(api.editarCompra(usuario, compra, json)).hasStatusOk();

        assertThat(coluna("valor", compra)).isEqualTo("-50.00");
        assertThat(coluna("descricao", compra)).isNull();
        assertThat(coluna("primeira_fatura", compra)).isEqualTo(seguinte + "-01");
        assertThat(coluna("ultima_fatura", compra)).isEqualTo(seguinte.plusMonths(1) + "-01");
        assertThat(coluna("fatura_escolhida", compra)).isEqualTo("true");
    }

    @Test
    void excluiACompra() {
        UUID compra = api.compra(usuario, cartao, 3, hoje);

        assertThat(api.excluirCompra(usuario, compra)).hasStatus(204);
        assertThat(api.excluirCompra(usuario, compra)).hasStatus(404);
    }

    @Test
    void semValorOuComMesMalFormatadoE400() {
        String semValor = """
                {"tipo":"COMPRA","parcelas":1,"data":"%s"}""".formatted(hoje);
        String mesErrado = """
                {"tipo":"COMPRA","valor":"-1.00","parcelas":1,"data":"%s","mesFatura":"01/2027"}""".formatted(hoje);

        assertThat(api.criarCompra(usuario, cartao, semValor)).hasStatus(400);
        assertThat(api.criarCompra(usuario, cartao, mesErrado)).hasStatus(400);
    }

    @Test
    void naoExcluiCategoriaUsadaPorCompra() {
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");
        UUID compra = api.compra(usuario, cartao, 1, hoje);
        assertThat(api.trocarCategoriaDaCompra(usuario, compra, pets)).hasStatusOk();

        regraDeNegocio(api.excluirCategoria(usuario, pets), "usada por uma compra no cartão");
    }

    // ---------- fatura paga ----------

    @Test
    void comFaturaPagaSoACategoriaMuda() {
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");
        UUID compra = api.compra(usuario, cartao, 1, hoje);
        pagar(aberta);

        String trecho = "já foi paga";
        regraDeNegocio(api.criarCompra(usuario, cartao, compraJson(1, hoje, null)), trecho);
        regraDeNegocio(api.editarCompra(usuario, compra, compraJson(2, hoje, null)), trecho);
        regraDeNegocio(api.excluirCompra(usuario, compra), trecho);
        assertThat(api.trocarCategoriaDaCompra(usuario, compra, mercado)).hasStatusOk();
    }

    @Test
    void compraEsperaOPagamentoEmAndamentoEERecusada() throws Exception {
        UUID dono = jdbc.queryForObject("SELECT user_id FROM cartao WHERE id = ?", UUID.class, cartao);
        TransactionTemplate transacao = new TransactionTemplate(transactionManager);

        CompletableFuture<MvcTestResult> compra = transacao.execute(status -> {
            cartaoRepository.buscarPorIdTravando(cartao, dono).orElseThrow();
            pagar(aberta);
            String json = compraJson(1, hoje, null);
            CompletableFuture<MvcTestResult> aoMesmoTempo =
                    CompletableFuture.supplyAsync(() -> api.criarCompra(usuario, cartao, json));
            assertThatThrownBy(() -> aoMesmoTempo.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
            return aoMesmoTempo;
        });

        // Sem a trava, a compra não veria o pagamento ainda não confirmado e entraria na fatura paga
        regraDeNegocio(compra.get(10, TimeUnit.SECONDS), "já foi paga");
    }

    @Test
    void travarOCartaoForaDeTransacaoEErro() {
        assertThatThrownBy(() -> cartaoRepository.buscarPorIdTravando(cartao, UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    // ---------- fatura da compra ----------

    @Test
    void faturaDaCompraSugereAAberta() {
        MvcTestResult resultado = api.faturaDaCompra(usuario, cartao, hoje);

        var json = assertThat(resultado).hasStatusOk().bodyJson();
        json.extractingPath("$.sugerida.mesReferencia").isEqualTo(aberta.toString());
        json.extractingPath("$.sugerida.situacao").isEqualTo("ABERTA");
        String futuras = "$.opcoes[?(@.situacao == 'FUTURA')].mesReferencia";
        String seguinte = aberta.plusMonths(1).toString();
        json.extractingPath(futuras).asArray().containsExactly(seguinte);
    }

    // ---------- parcelada em andamento ----------

    @Test
    void emAndamentoMostraONumeroOriginalNaFaturaENosPagamentos() {
        MvcTestResult criada = api.criarCompraEmAndamento(usuario, cartao, emAndamentoJson(aberta, true));

        assertThat(criada).hasStatus(201);
        var compra = assertThat(criada).bodyJson();
        compra.extractingPath("$.valor").isEqualTo("-400.00");
        compra.extractingPath("$.parcelas").isEqualTo(4);
        compra.extractingPath("$.parcelasAnteriores").isEqualTo(6);
        YearMonth primeira = aberta.plusMonths(1);
        compra.extractingPath("$.primeiraFatura").isEqualTo(primeira.toString());

        var item = assertThat(api.fatura(usuario, cartao, primeira)).bodyJson();
        item.extractingPath("$.itens[0].parcela").isEqualTo(1);
        item.extractingPath("$.itens[0].parcelas").isEqualTo(4);
        item.extractingPath("$.itens[0].parcelasAnteriores").isEqualTo(6);
        assertThat(api.parceladas(usuario, cartao))
                .bodyJson()
                .extractingPath("$.compras[0].parcelasAnteriores")
                .isEqualTo(6);

        pagar(primeira);
        var paga = assertThat(api.comprasPagas(usuario, YearMonth.from(hoje))).bodyJson();
        paga.extractingPath("$[0].parcela").isEqualTo(1);
        paga.extractingPath("$[0].parcelasAnteriores").isEqualTo(6);
    }

    @Test
    void emAndamentoSemUmCampoE400ESemAFaturaAtualCertaE422() {
        String json = emAndamentoJson(aberta, false);

        assertThat(api.criarCompraEmAndamento(usuario, cartao, json.replace("\"pagas\":5,", "")))
                .hasStatus(400);
        assertThat(api.criarCompraEmAndamento(usuario, cartao, json.replace("\"faturaAtualIncluida\":false,", "")))
                .hasStatus(400);
        String outraFatura = emAndamentoJson(aberta.minusMonths(1), false);
        regraDeNegocio(api.criarCompraEmAndamento(usuario, cartao, outraFatura), "A fatura atual agora é a de");
    }

    /** As anteriores são só para mostrar: fatura, limite e painel contam o mesmo que numa compra comum. */
    @Test
    void emAndamentoContaOMesmoQueUmaCompraComum() {
        UUID outro = api.cartao(usuario, "Inter", conta);
        jdbc.update("UPDATE cartao SET limite = 5000 WHERE id IN (?, ?)", cartao, outro);
        assertThat(api.criarCompraEmAndamento(usuario, cartao, emAndamentoJson(aberta, false)))
                .hasStatus(201);
        String comum = compraJson(5, hoje, null).replace("-300.00", "-500.00");
        assertThat(api.criarCompra(usuario, outro, comum)).hasStatus(201);

        for (int mes = 0; mes <= 5; mes++) {
            YearMonth fatura = aberta.plusMonths(mes);
            String total = ApiFinanceira.ler(api.fatura(usuario, cartao, fatura), "$.total");
            assertThat(total).isEqualTo(mes < 5 ? "-100.00" : "0.00");
            assertThat(ApiFinanceira.ler(api.fatura(usuario, outro, fatura), "$.total"))
                    .isEqualTo(total);
        }
        var cartoes = assertThat(api.listarCartoes(usuario)).bodyJson();
        cartoes.extractingPath("$[0].limiteDisponivel").isEqualTo("4500.00");
        cartoes.extractingPath("$[1].limiteDisponivel").isEqualTo("4500.00");

        pagar(cartao, aberta);
        pagar(outro, aberta);
        var pagas = assertThat(api.comprasPagas(usuario, YearMonth.from(hoje))).bodyJson();
        pagas.extractingPath("$[*].valor").asArray().containsExactly("-100.00", "-100.00");
        assertThat(api.gastosPorCategoria(usuario, YearMonth.from(hoje).toString()))
                .hasStatusOk()
                .bodyText()
                .contains("200.00");
    }

    // ---------- cartão já em uso e mudança de datas ----------

    @Test
    void cadastroAceitaOFormatoNovoEOAntigoMasNaoMisturados() {
        String antigo = "{\"descricao\":\"Celular\",\"valorDaParcela\":\"-100.00\",\"faltam\":4}";
        String novo = emAndamentoJson(aberta, true);
        String outraResposta = emAndamentoJson(aberta, false);

        MvcTestResult criado = api.criarCartao(usuario, cartaoCom(novo + "," + outraResposta + "," + antigo));

        assertThat(criado).hasStatus(201);
        UUID inter = UUID.fromString(ApiFinanceira.ler(criado, "$.id"));
        String sql = "SELECT valor || '/' || parcelas || '/' || parcelas_anteriores FROM compra WHERE cartao_id = ?";
        assertThat(jdbc.queryForList(sql, String.class, inter))
                .containsExactlyInAnyOrder("-400.00/4/6", "-500.00/5/5", "-400.00/4/0");

        String misturado = novo.replace("}", ",\"faltam\":4}");
        assertThat(api.criarCartao(usuario, cartaoCom(misturado))).hasStatus(400);
        assertThat(api.criarCartao(usuario, cartaoCom("{\"descricao\":\"Nada\"}")))
                .hasStatus(400);
        assertThat(api.criarCartao(usuario, cartaoCom(novo.replace("\"pagas\":5,", ""))))
                .hasStatus(400);
    }

    private String cartaoCom(String parcelas) {
        String semLista = cartaoJson("Inter", conta);
        int fim = semLista.lastIndexOf('}');
        return semLista.substring(0, fim) + ",\"parcelasEmAndamento\":[" + parcelas + "]}";
    }

    @Test
    void cartaoEmUsoGravaAsComprasJunto() {
        String json = """
                {"nome":"Inter","contaId":"%s","fechamento":{"tipo":"DIA_FIXO","numero":5},
                 "vencimento":{"tipo":"DIA_FIXO","numero":10},
                 "valoresIniciais":[{"mesReferencia":"%s","valor":"-850.00"}],
                 "parcelasEmAndamento":[{"descricao":"Celular","valorDaParcela":"-100.00","faltam":4}]}""".formatted(conta, aberta);

        MvcTestResult criado = api.criarCartao(usuario, json);

        assertThat(criado).hasStatus(201);
        UUID inter = UUID.fromString(ApiFinanceira.ler(criado, "$.id"));
        String resumo = "string_agg(valor || '/' || parcelas, ' ' ORDER BY parcelas)";
        String sql = "SELECT " + resumo + " FROM compra WHERE cartao_id = ?";
        assertThat(jdbc.queryForObject(sql, String.class, inter)).isEqualTo("-850.00/1 -400.00/4");
    }

    @Test
    void mudarAsDatasDoCartaoRecalculaAFaturaGravada() {
        UUID compra = api.compra(usuario, cartao, 1, hoje);
        // Simula uma compra que ficou na fatura errada: só as datas novas a trazem de volta
        String mover = "UPDATE compra SET primeira_fatura = ?, ultima_fatura = ? WHERE id = ?";
        LocalDate longe = aberta.plusMonths(5).atDay(1);
        jdbc.update(mover, longe, longe, compra);

        String json = cartaoJson("Nubank", conta);
        assertThat(api.editarCartao(usuario, cartao, json)).hasStatusOk();
        assertThat(coluna("primeira_fatura", compra)).isEqualTo(longe.toString());

        String outrasDatas = json.replace("\"numero\":5", "\"numero\":6");
        assertThat(api.editarCartao(usuario, cartao, outrasDatas)).hasStatusOk();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(6), RegraDeData.diaFixo(10));
        YearMonth esperada = CicloDoCartao.semAjustes(regras).faturaDe(hoje);
        YearMonth primeira = YearMonth.from(LocalDate.parse(primeiraFaturaDoCartao()));
        if (esperada.isBefore(primeira)) {
            esperada = aberta.plusMonths(5); // antes da primeira fatura do cartão, a compra fica onde está
        }
        assertThat(coluna("primeira_fatura", compra)).isEqualTo(esperada + "-01");
    }
}
