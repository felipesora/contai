package br.com.contai.api.painel;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.ContasNoPassado;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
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
 * {@code GET /api/painel/meses} com o banco e o filtro de segurança reais (issue #184). O relógio é o real: tudo é
 * lançado hoje e conferido no mês atual. Mês futuro e o ano com hoje em dezembro ou em janeiro estão no
 * MesesDoPainelUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelMesesIntegracaoTest {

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

    private MvcTestResult doAno(UsuarioLogado quem) {
        return api.mesesDoPainel(quem, String.valueOf(mesAtual.getYear()));
    }

    /** O item do mês atual, como JSON. */
    private Map<String, Object> doMesAtual(UsuarioLogado quem) {
        MvcTestResult resultado = doAno(quem);
        assertThat(resultado).hasStatusOk();
        return JsonPath.read(ApiFinanceira.corpo(resultado), "$[" + (mesAtual.getMonthValue() - 1) + "]");
    }

    private Map<String, Object> mes(String receitas, String despesas, String investimentos) {
        return Map.of(
                "mes", mesAtual.toString(),
                "receitas", receitas,
                "despesas", despesas,
                "investimentos", investimentos);
    }

    /** Cartão com uma compra de 300 numa fatura já fechada, como no FaturasIntegracaoTest; devolve o mês dela. */
    private YearMonth compraNoCartao(UsuarioLogado quem, UUID conta, UUID cartao) {
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        YearMonth fechada = CicloDoCartao.semAjustes(regras).faturaDe(hoje).minusMonths(1);
        UUID compra = api.compra(quem, cartao, 1, hoje);
        // A API não deixa lançar antes da primeira fatura de um cartão novo
        LocalDate mes = fechada.atDay(1);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", mes, cartao);
        String mover = "UPDATE compra SET primeira_fatura = ?, ultima_fatura = ?, fatura_escolhida = true WHERE id = ?";
        jdbc.update(mover, mes, mes, compra);
        return fechada;
    }

    /** Receita, despesa, saldo inicial e os quatro tipos de transferência, todos de hoje. */
    private void montarMesDe(UsuarioLogado quem) {
        UUID corrente = api.conta(quem, "3000.00");
        UUID poupanca = api.conta(quem, "1000.00");
        UUID reserva = api.contaDeInvestimento(quem, "Reserva", "10000.00");
        UUID umProduto = api.conta(quem, "200.00");
        UUID outroProduto = api.conta(quem, "0.00");
        api.lancamento(quem, corrente, "RECEITA", "5000.00", hoje, null);
        api.lancamento(quem, corrente, "DESPESA", "-1200.00", hoje, null);
        api.aplicar(quem, corrente, reserva, "500.00", hoje);
        api.resgatar(quem, reserva, corrente, "800.00", hoje);
        api.transferencia(quem, corrente, poupanca, "100.00", hoje);
        // Entre dois produtos: a API não cria mais, então as contas viram investimento depois
        api.transferencia(quem, umProduto, outroProduto, "200.00", hoje);
        jdbc.update(
                "UPDATE conta SET tipo = 'INVESTIMENTO', produto = 'CDB' WHERE id IN (?, ?)", umProduto, outroProduto);
    }

    @Test
    void somaReceitasDespesasEInvestimentosDoMes() {
        montarMesDe(a);

        // Investiu 500 e resgatou 800: o resgate não desconta nada
        assertThat(doMesAtual(a)).isEqualTo(mes("5000.00", "1200.00", "500.00"));
    }

    @Test
    void compraNaoPagaNaoMudaNadaEOPagamentoEntraNoMesEmQueFoiFeito() {
        UUID conta = api.conta(a, "1000.00");
        new ContasNoPassado(jdbc).informadaEm(conta, hoje.minusDays(60));
        UUID cartao = api.cartao(a, "Nubank", conta);
        YearMonth fatura = compraNoCartao(a, conta, cartao);

        assertThat(doMesAtual(a)).isEqualTo(mes("0.00", "0.00", "0.00"));

        assertThat(api.pagarFatura(a, cartao, fatura, hoje, conta, "-300.00")).hasStatus(201);

        assertThat(doMesAtual(a)).isEqualTo(mes("0.00", "300.00", "0.00"));
    }

    @Test
    void contaArquivadaConta() {
        UUID conta = api.conta(a, "0.00");
        UUID reserva = api.contaDeInvestimento(a, "Reserva", "1.00");
        api.lancamento(a, conta, "RECEITA", "100.00", hoje, null);
        api.lancamento(a, conta, "DESPESA", "-40.00", hoje, null);
        api.aplicar(a, conta, reserva, "60.00", hoje);
        assertThat(api.arquivarConta(a, conta)).hasStatus(204);
        api.arquivarInvestimento(a, reserva);

        assertThat(doMesAtual(a)).isEqualTo(mes("100.00", "40.00", "60.00"));
    }

    @Test
    void sempreDozeMesesComFuturoNuloEMesVazioZero() {
        MvcTestResult resultado = doAno(a);

        assertThat(resultado).hasStatusOk();
        List<Map<String, Object>> meses = JsonPath.read(ApiFinanceira.corpo(resultado), "$");
        assertThat(meses).hasSize(12);
        for (Month m : Month.values()) {
            YearMonth mes = mesAtual.withMonth(m.getValue());
            Map<String, Object> item = meses.get(m.getValue() - 1);
            assertThat(item).containsEntry("mes", mes.toString());
            Object esperado = mes.isAfter(mesAtual) ? null : "0.00";
            assertThat(item)
                    .containsEntry("receitas", esperado)
                    .containsEntry("despesas", esperado)
                    .containsEntry("investimentos", esperado);
        }
    }

    @Test
    void anoQueVemTodoNuloEAnoPassadoTodoZero() {
        assertThat(api.mesesDoPainel(a, String.valueOf(mesAtual.getYear() + 1)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].receitas")
                .asArray()
                .containsOnlyNulls();
        assertThat(api.mesesDoPainel(a, String.valueOf(mesAtual.getYear() - 1)))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].despesas")
                .asArray()
                .hasSize(12)
                .containsOnly("0.00");
    }

    @Test
    void anoInvalidoE400() {
        assertThat(api.mesesDoPainel(a, "dois mil")).hasStatus(400);
        assertThat(api.mesesDoPainel(a, "0")).hasStatus(400);
        assertThat(api.mesesDoPainel(a, "10000")).hasStatus(400);
        assertThat(mvc.get()
                        .uri("/api/painel/meses")
                        .cookie(a.sessao().access())
                        .exchange())
                .hasStatus(400);
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get().uri("/api/painel/meses?ano=2027").exchange()).hasStatus(401);
    }

    @Test
    void nadaDeBEntraNaSomaDeA() {
        montarMesDe(b);

        assertThat(doMesAtual(a)).isEqualTo(mes("0.00", "0.00", "0.00"));
    }
}
