package br.com.contai.api.cartao;

import static br.com.contai.api.support.ApiFinanceira.cartaoJson;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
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
 * Isolamento entre usuários (ADR 0010, issue #174): A não vê nem muda cartão de B, e não usa conta de B num cartão. A
 * resposta é sempre 404, como se não existisse, e o de B fica como estava.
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
    void aNaoUsaContaDeB() {
        UUID cartaoDeA = api.cartao(a, "Cartão de A", contaDeA);

        naoEncontrado(api.criarCartao(a, cartaoJson("De A", contaDeB)));
        naoEncontrado(api.editarCartao(a, cartaoDeA, cartaoJson("De A", contaDeB)));
    }
}
