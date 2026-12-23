package br.com.contai.api.investimento;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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

/** {@code /api/investimentos}. As escritas vêm na #291: até lá, o valor informado entra direto no banco. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class InvestimentoIntegracaoTest {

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
    EntityManagerFactory emf;

    ApiFinanceira api;
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate hoje;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
    }

    private UUID informar(UUID produto, String valor, LocalDate data) {
        return jdbc.queryForObject(
                """
                INSERT INTO valor_produto (user_id, conta_id, valor, data, informado_em)
                SELECT user_id, id, ?, ?, ? FROM conta WHERE id = ? RETURNING id
                """, UUID.class, new BigDecimal(valor), data, Timestamp.from(clock.instant()), produto);
    }

    private static void campo(MvcTestResult resultado, String caminho, Object esperado) {
        assertThat(resultado).bodyJson().extractingPath(caminho).isEqualTo(esperado);
    }

    @Test
    void semProdutosVemZeradoESemRendimento() {
        MvcTestResult lista = api.listarInvestimentos(a, false);

        assertThat(lista).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"total":{"valorAtual":"0.00","aplicado":"0.00","resgatado":"0.00","rendimento":null,
                          "rendimentoPercentual":null},
                 "produtos":[]}""");
    }

    @Test
    void contasQueJaExistiamAparecemComoProdutosESoAsDeInvestimento() {
        api.conta(a, "777.00");
        UUID cdb = api.contaDeInvestimento(a, "CDB Reserva", "6000.00");
        UUID tesouro = api.contaDeInvestimento(a, "Tesouro", "500.00");
        informar(cdb, "6231.75", hoje);

        MvcTestResult lista = api.listarInvestimentos(a, false);

        assertThat(lista).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"total":{"valorAtual":"6731.75","aplicado":"6500.00","resgatado":"0.00","rendimento":"231.75",
                          "rendimentoPercentual":"3.6"},
                 "produtos":[
                  {"id":"%s","nome":"CDB Reserva","tipo":"CDB","instituicao":"Banco","valorAtual":"6231.75",
                   "aplicado":"6000.00","resgatado":"0.00","rendimento":"231.75","rendimentoPercentual":"3.9",
                   "atualizadoEm":"%s","aplicadoInicial":"6000.00","dataReferencia":"%s","arquivado":false},
                  {"id":"%s","nome":"Tesouro","tipo":"CDB","instituicao":"Banco","valorAtual":"500.00",
                   "aplicado":"500.00","resgatado":"0.00","rendimento":null,"rendimentoPercentual":null,
                   "atualizadoEm":null,"aplicadoInicial":"500.00","dataReferencia":"%s","arquivado":false}]}""".formatted(cdb, hoje, hoje, tesouro, hoje));
    }

    @Test
    void arquivadoSaiDaListaEDoTotalESegueComDetalhe() {
        UUID cdb = api.contaDeInvestimento(a, "CDB", "100.00");
        api.contaDeInvestimento(a, "Tesouro", "500.00");
        assertThat(api.arquivarConta(a, cdb)).hasStatus2xxSuccessful();

        campo(api.listarInvestimentos(a, false), "$.total.valorAtual", "500.00");
        MvcTestResult arquivados = api.listarInvestimentos(a, true);
        campo(arquivados, "$.total.valorAtual", "100.00");
        campo(arquivados, "$.produtos.length()", 1);
        campo(arquivados, "$.produtos[0].arquivado", true);
        campo(api.detalharInvestimento(a, cdb), "$.arquivado", true);
    }

    @Test
    void detalheTrazOsCamposDoProdutoEOHistoricoDoMaisNovoParaOMaisAntigo() {
        UUID nubank = api.conta(a, "5000.00");
        UUID cdb = api.contaDeInvestimento(a, "CDB", "1000.00");
        UUID aplicacao = api.transferencia(a, nubank, cdb, "500.00", hoje);
        UUID valor = informar(cdb, "1563.35", hoje);
        UUID resgate = api.transferencia(a, cdb, nubank, "200.00", hoje);

        MvcTestResult detalhe = api.detalharInvestimento(a, cdb);

        assertThat(detalhe).hasStatusOk();
        campo(detalhe, "$.id", cdb.toString());
        campo(detalhe, "$.valorAtual", "1363.35");
        campo(detalhe, "$.aplicado", "1500.00");
        campo(detalhe, "$.resgatado", "200.00");
        campo(detalhe, "$.rendimento", "63.35");
        campo(detalhe, "$.aplicadoInicial", "1000.00");
        campo(detalhe, "$.historico[*].tipo", List.of("RESGATE", "VALOR", "APLICACAO"));
        campo(detalhe, "$.historico[0].transferenciaId", resgate.toString());
        campo(detalhe, "$.historico[0].valor", "200.00");
        campo(detalhe, "$.historico[0].variacao", null);
        campo(detalhe, "$.historico[1].id", valor.toString());
        campo(detalhe, "$.historico[1].variacao", "63.35");
        campo(detalhe, "$.historico[1].conta", null);
        campo(detalhe, "$.historico[2].transferenciaId", aplicacao.toString());
        campo(detalhe, "$.historico[2].conta.id", nubank.toString());
        campo(detalhe, "$.historico[2].conta.arquivada", false);
    }

    @Test
    void receitaEDespesaAntigasAparecemNoHistorico() {
        UUID conta = api.conta(a, "1000.00");
        api.lancamento(a, conta, "RECEITA", "50.00", hoje, null);
        api.despesa(a, conta, hoje);
        jdbc.update("UPDATE conta SET tipo = 'INVESTIMENTO', produto = 'CDB' WHERE id = ?", conta);

        MvcTestResult detalhe = api.detalharInvestimento(a, conta);

        campo(detalhe, "$.historico[*].tipo", List.of("DESPESA", "RECEITA"));
        campo(detalhe, "$.historico[0].valor", "10.00");
        campo(detalhe, "$.valorAtual", "1040.00");
        campo(detalhe, "$.aplicado", "1000.00");
    }

    @Test
    void contaComumE404() {
        MvcTestResult resultado = api.detalharInvestimento(a, api.conta(a, "10.00"));

        assertThat(resultado).hasStatus(404);
        campo(resultado, "$.erro", "NAO_ENCONTRADO");
        campo(resultado, "$.mensagem", "Investimento não encontrado.");
    }

    @Test
    void usuarioBNaoVeListaTotalNemDetalheDeA() {
        UUID cdbDeA = api.contaDeInvestimento(a, "CDB", "1000.00");
        informar(cdbDeA, "1100.00", hoje);
        api.contaDeInvestimento(b, "Tesouro", "30.00");

        MvcTestResult lista = api.listarInvestimentos(b, false);
        campo(lista, "$.produtos[*].nome", List.of("Tesouro"));
        campo(lista, "$.total.valorAtual", "30.00");
        campo(lista, "$.total.rendimento", null);
        assertThat(api.detalharInvestimento(b, cdbDeA)).hasStatus(404);
    }

    @Test
    void semSessaoE401() {
        assertThat(mvc.get().uri("/api/investimentos").exchange()).hasStatus(401);
    }

    /** ADR 0028: buscar tudo de uma vez, e não produto por produto. */
    @Test
    void oNumeroDeConsultasNaoCresceComOsProdutos() {
        informar(api.contaDeInvestimento(a, "Um", "100.00"), "101.00", hoje);
        long comUm = consultasDaLista();
        assertThat(comUm).isPositive();

        informar(api.contaDeInvestimento(a, "Dois", "100.00"), "101.00", hoje);
        informar(api.contaDeInvestimento(a, "Três", "100.00"), "101.00", hoje);

        assertThat(consultasDaLista()).isEqualTo(comUm);
    }

    private long consultasDaLista() {
        Statistics estatisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estatisticas.setStatisticsEnabled(true);
        estatisticas.clear();
        try {
            assertThat(api.listarInvestimentos(a, false)).hasStatusOk();
            return estatisticas.getPrepareStatementCount();
        } finally {
            estatisticas.setStatisticsEnabled(false);
        }
    }
}
