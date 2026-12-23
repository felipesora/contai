package br.com.contai.api.cartao;

import static br.com.contai.api.support.ApiFinanceira.cartaoJson;
import static br.com.contai.api.support.ApiFinanceira.compraJson;
import static br.com.contai.api.support.ApiFinanceira.emAndamentoJson;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Isolamento entre usuários (ADR 0010, issues #174, #175 e #178): A não vê nem muda cartão ou compra de B, e não usa
 * conta nem categoria de B. A resposta é sempre 404, como se não existisse, e o que é de B fica como estava.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoCartoesIntegracaoTest {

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
    UsuarioLogado a;
    UsuarioLogado b;
    UUID contaDeA;
    UUID contaDeB;
    UUID cartaoDeB;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        contaDeA = api.conta(a, "100.00");
        contaDeB = api.conta(b, "100.00");
        cartaoDeB = api.cartao(b, "Cartão de B", contaDeB);
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    @Test
    void aNaoVeCartaoDeBNaLista() {
        var lista = assertThat(api.listarCartoes(a)).hasStatusOk().bodyJson();

        String caminho = "$[?(@.id == '%s')]".formatted(cartaoDeB);
        lista.extractingPath(caminho).asArray().isEmpty();
    }

    @Test
    void aNaoMudaCartaoDeB() {
        naoEncontrado(api.editarCartao(a, cartaoDeB, cartaoJson("De A", contaDeA)));
        naoEncontrado(api.arquivarCartao(a, cartaoDeB));
        naoEncontrado(api.desarquivarCartao(a, cartaoDeB));
        naoEncontrado(api.excluirCartao(a, cartaoDeB));

        var lista = assertThat(api.listarCartoes(b)).hasStatusOk().bodyJson();
        String caminho = "$[?(@.id == '%s')].nome".formatted(cartaoDeB);
        lista.extractingPath(caminho).asArray().containsExactly("Cartão de B");
    }

    @Test
    void aNaoMudaCompraDeB() {
        LocalDate hoje = calendario.hoje();
        UUID compraDeB = api.compra(b, cartaoDeB, 1, hoje);

        naoEncontrado(api.criarCompra(a, cartaoDeB, compraJson(1, hoje, null)));
        naoEncontrado(api.criarCompraEmAndamento(a, cartaoDeB, emAndamentoJson(YearMonth.from(hoje), false)));
        naoEncontrado(api.editarCompra(a, compraDeB, compraJson(2, hoje, null)));
        naoEncontrado(api.trocarCategoriaDaCompra(a, compraDeB, null));
        naoEncontrado(api.excluirCompra(a, compraDeB));
        naoEncontrado(api.faturaDaCompra(a, cartaoDeB, hoje));
        naoEncontrado(api.parceladas(a, cartaoDeB));
    }

    @Test
    void aNaoUsaCategoriaDeB() {
        LocalDate hoje = calendario.hoje();
        UUID cartaoDeA = api.cartao(a, "Cartão de A", contaDeA);
        UUID compraDeA = api.compra(a, cartaoDeA, 1, hoje);
        UUID categoriaDeB = api.categoria(b, "De B " + UUID.randomUUID(), "DESPESA");

        naoEncontrado(api.criarCompra(a, cartaoDeA, compraJson(1, hoje, categoriaDeB)));
        String emAndamento =
                emAndamentoJson(YearMonth.from(hoje), false).replace("{", "{\"categoriaId\":\"" + categoriaDeB + "\",");
        naoEncontrado(api.criarCompraEmAndamento(a, cartaoDeA, emAndamento));
        naoEncontrado(api.editarCompra(a, compraDeA, compraJson(1, hoje, categoriaDeB)));
        naoEncontrado(api.trocarCategoriaDaCompra(a, compraDeA, categoriaDeB));
    }

    @Test
    void aNaoUsaContaDeB() {
        UUID cartaoDeA = api.cartao(a, "Cartão de A", contaDeA);

        naoEncontrado(api.criarCartao(a, cartaoJson("De A", contaDeB)));
        naoEncontrado(api.editarCartao(a, cartaoDeA, cartaoJson("De A", contaDeB)));
    }

    @Test
    void aNaoUsaCartaoDeBEmRecorrencia() {
        LocalDate hoje = calendario.hoje();
        YearMonth mes = YearMonth.from(hoje);
        UUID netflix = api.netflix(a, api.cartao(a, "Cartão de A", contaDeA), mes);

        naoEncontrado(api.criarNetflix(a, cartaoDeB, mes));
        naoEncontrado(api.editarRecorrencia(a, netflix, """
                {"nome":"Netflix","valor":"-40.00","cartaoId":"%s",
                 "regra":{"tipo":"DIA_FIXO","numero":15}}""".formatted(cartaoDeB)));
        naoEncontrado(api.confirmarNoCartao(a, netflix, mes, "-40.00", hoje, cartaoDeB));
    }

    @Test
    void aNaoConfirmaRecorrenciaDeBNoProprioCartao() {
        LocalDate hoje = calendario.hoje();
        YearMonth mes = YearMonth.from(hoje);
        UUID cartaoDeA = api.cartao(a, "Cartão de A", contaDeA);
        UUID netflixDeB = api.netflix(b, cartaoDeB, mes);

        naoEncontrado(api.confirmarNoCartao(a, netflixDeB, mes, "-40.00", hoje, cartaoDeA));
        assertThat(api.confirmarNoCartao(b, netflixDeB, mes, "-40.00", hoje, cartaoDeB))
                .hasStatus(201);
    }
}
