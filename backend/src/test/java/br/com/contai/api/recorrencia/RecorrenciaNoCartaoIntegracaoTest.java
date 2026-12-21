package br.com.contai.api.recorrencia;

import static br.com.contai.api.support.ApiFinanceira.ler;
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
 * Recorrência no cartão com o filtro de segurança real (issue #178): do cadastro ao pagamento da fatura. O relógio é o
 * real: a Netflix começa no mês atual, e a confirmação usa a data de hoje.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class RecorrenciaNoCartaoIntegracaoTest {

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
    UUID conta;
    UUID cartao;
    UUID netflix;

    @BeforeEach
    void criarNetflix() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
        conta = api.conta(usuario, "100.00");
        cartao = api.cartao(usuario, "Nubank", conta);
        netflix = api.netflix(usuario, cartao, mesAtual);
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    private MvcTestResult confirmarHoje() {
        return api.confirmarNoCartao(usuario, netflix, mesAtual, "-40.00", hoje, cartao);
    }

    @Test
    void listaComOCartaoEAContaNula() {
        assertThat(api.listarRecorrencias(usuario)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                [{"id":"%s","conta":null,"cartao":{"id":"%s","nome":"Nubank","arquivado":false}}]""".formatted(
                        netflix, cartao));
    }

    @Test
    void previstoTrazOCartaoEAFatura() {
        LocalDate dia15 = mesAtual.plusMonths(1).atDay(15);
        // O cartão fecha no dia 5: o dia 15 é sempre da fatura do mês seguinte
        assertThat(api.previstos(usuario, mesAtual.plusMonths(1)))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                {"doMes":[{"data":"%s","conta":null,"cartao":{"id":"%s"},"lancamentoId":null,
                  "compraId":null,"faturaPrevista":"%s"}]}""".formatted(dia15, cartao, mesAtual.plusMonths(2)));
    }

    @Test
    void confirmarCriaACompraESoPagarAFaturaMudaOSaldo() {
        MvcTestResult resultado = confirmarHoje();

        assertThat(resultado).hasStatus(201).bodyJson().isLenientlyEqualTo("""
                {"lancamento":null,
                 "compra":{"cartaoId":"%s","tipo":"COMPRA","valor":"-40.00","parcelas":1,"data":"%s",
                  "descricao":"Netflix"}}""".formatted(cartao, hoje));
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("100.00");
        String compra = ler(resultado, "$.compra.id");
        assertThat(api.previstos(usuario, mesAtual))
                .bodyJson()
                .extractingPath("$.doMes[?(@.compraId == '%s')].situacao".formatted(compra))
                .asArray()
                .containsExactly("CONFIRMADO");

        // A fatura de hoje ainda está aberta: passa para a anterior, já fechada, que dá para pagar
        YearMonth fechada =
                YearMonth.parse(ler(resultado, "$.compra.primeiraFatura")).minusMonths(1);
        LocalDate mes = fechada.atDay(1);
        jdbc.update("UPDATE cartao SET primeira_fatura = ? WHERE id = ?", mes, cartao);
        String mover = "UPDATE compra SET primeira_fatura = ?, ultima_fatura = ?, fatura_escolhida = true WHERE id = ?";
        jdbc.update(mover, mes, mes, UUID.fromString(compra));
        assertThat(api.pagarFatura(usuario, cartao, fechada, hoje, conta, "-40.00"))
                .hasStatus(201);
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("60.00");
    }

    @Test
    void confirmarDuasVezesCriaUmaCompraSo() {
        assertThat(confirmarHoje()).hasStatus(201);

        regraDeNegocio(confirmarHoje(), "Este mês já foi confirmado.");
    }

    @Test
    void excluirACompraDevolveOPrevisto() {
        YearMonth proximo = mesAtual.plusMonths(1);
        MvcTestResult confirmada = api.confirmarNoCartao(usuario, netflix, proximo, "-40.00", hoje, cartao);
        UUID compra = UUID.fromString(ler(confirmada, "$.compra.id"));
        assertThat(api.excluirRecorrencia(usuario, netflix)).hasStatus(422);

        assertThat(api.excluirCompra(usuario, compra)).hasStatus(204);

        assertThat(api.previstos(usuario, proximo)).bodyJson().isLenientlyEqualTo("""
                {"doMes":[{"mesReferencia":"%s","situacao":"PREVISTO","compraId":null}]}""".formatted(proximo));
        assertThat(api.confirmarNoCartao(usuario, netflix, proximo, "-40.00", hoje, cartao))
                .hasStatus(201);
    }

    @Test
    void naoEncerraAntesDoMesConfirmadoNoCartao() {
        YearMonth proximo = mesAtual.plusMonths(1);
        assertThat(api.confirmarNoCartao(usuario, netflix, proximo, "-40.00", hoje, cartao))
                .hasStatus(201);

        assertThat(api.encerrar(usuario, netflix, mesAtual)).hasStatus(422);
        assertThat(api.encerrar(usuario, netflix, proximo)).hasStatusOk();
    }

    @Test
    void contaECartaoJuntosOuNenhumE422() {
        String semDestino = "Informe a conta ou o cartão da recorrência.";
        regraDeNegocio(api.criarRecorrencia(usuario, """
                {"nome":"Netflix","tipo":"DESPESA","valor":"-40.00","frequencia":"MENSAL",
                 "regra":{"tipo":"DIA_FIXO","numero":15},"inicio":"%s"}""".formatted(mesAtual)), semDestino);
        String mensagem = "Informe a conta ou o cartão: um dos dois.";
        regraDeNegocio(api.confirmar(usuario, netflix, mesAtual, """
                {"valor":"-40.00","data":"%s"}""".formatted(hoje)), mensagem);
        regraDeNegocio(api.confirmar(usuario, netflix, mesAtual, """
                {"valor":"-40.00","data":"%s","contaId":"%s","cartaoId":"%s"}""".formatted(hoje, conta, cartao)), mensagem);
    }

    @Test
    void cartaoArquivadoNaoConfirma() {
        assertThat(api.arquivarCartao(usuario, cartao)).hasStatus(204);

        assertThat(confirmarHoje()).hasStatus(422);
    }

    @Test
    void trocarOCartaoPelaContaEConfirmarCriaOLancamento() {
        assertThat(api.editarRecorrencia(usuario, netflix, """
                {"nome":"Netflix","valor":"-40.00","contaId":"%s",
                 "regra":{"tipo":"DIA_FIXO","numero":15}}""".formatted(conta)))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                {"conta":{"id":"%s"},"cartao":null}""".formatted(conta));

        api.confirmado(usuario, netflix, mesAtual, "-40.00", hoje, conta);
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("60.00");
    }
}
