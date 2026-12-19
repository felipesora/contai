package br.com.contai.api.recorrencia;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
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
 * Isolamento entre usuários (ADR 0010, issue #152): A não vê nem edita recorrência de B, e não usa conta nem
 * categoria de B numa recorrência. A resposta é sempre 404, como se não existisse, e a de B fica como estava.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoRecorrenciasIntegracaoTest {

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
    YearMonth mesAtual;
    UUID contaDeA;
    UUID contaDeB;
    UUID categoriaDeB;
    UUID recorrenciaDeB;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        mesAtual = YearMonth.from(calendario.hoje());
        contaDeA = api.conta(a, "100.00");
        contaDeB = api.conta(b, "100.00");
        categoriaDeB = api.categoria(b, "Bônus de B", "RECEITA");
        recorrenciaDeB = api.salario(b, contaDeB, categoriaDeB, mesAtual);
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    @Test
    void aNaoVeRecorrenciaDeBNaLista() {
        assertThat(api.listarRecorrencias(a))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(recorrenciaDeB))
                .asArray()
                .isEmpty();
    }

    @Test
    void aNaoEditaRecorrenciaDeB() {
        naoEncontrado(api.editarSalario(a, recorrenciaDeB, contaDeA, null));

        assertThat(api.listarRecorrencias(b))
                .bodyJson()
                .extractingPath("$[0].nome")
                .isEqualTo("Salário");
    }

    @Test
    void aNaoCriaRecorrenciaComContaDeB() {
        naoEncontrado(api.criarSalario(a, contaDeB, null, mesAtual));
    }

    @Test
    void aNaoCriaRecorrenciaComCategoriaDeB() {
        naoEncontrado(api.criarSalario(a, contaDeA, categoriaDeB, mesAtual));
    }

    @Test
    void aNaoTrocaParaContaOuCategoriaDeB() {
        UUID recorrenciaDeA = api.salario(a, contaDeA, null, mesAtual);

        naoEncontrado(api.editarSalario(a, recorrenciaDeA, contaDeB, null));
        naoEncontrado(api.editarSalario(a, recorrenciaDeA, contaDeA, categoriaDeB));
    }

    @Test
    void recorrenciaDeBNaoImpedeAExcluirContaDeA() {
        assertThat(api.excluirConta(a, contaDeA)).hasStatus(204);
    }
}
