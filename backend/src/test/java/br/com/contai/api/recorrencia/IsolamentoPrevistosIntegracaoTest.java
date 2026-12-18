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
 * Isolamento entre usuários (ADR 0010, issue #153): A não vê os previstos de B e não pula, desfaz nem ajusta um mês
 * da recorrência de B. A resposta é 404, e os previstos de B ficam como estavam.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoPrevistosIntegracaoTest {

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
    YearMonth proximo;
    UUID recorrenciaDeB;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        proximo = YearMonth.from(calendario.hoje()).plusMonths(1);
        recorrenciaDeB = api.salario(b, api.conta(b, "100.00"), null, proximo);
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    private void previstoDeBContinuaPendente() {
        assertThat(api.previstos(b, proximo)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                        {"doMes":[{"recorrenciaId":"%s","situacao":"PREVISTO","dataAjustada":false}]}""".formatted(
                        recorrenciaDeB));
    }

    @Test
    void aNaoVeOsPrevistosDeB() {
        assertThat(api.previstos(a, proximo)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"atrasados":[],"doMes":[]}""");
    }

    @Test
    void aNaoPulaMesDeB() {
        naoEncontrado(api.pular(a, recorrenciaDeB, proximo));

        previstoDeBContinuaPendente();
    }

    @Test
    void aNaoDesfazOPuloDeB() {
        assertThat(api.pular(b, recorrenciaDeB, proximo)).hasStatus(204);

        naoEncontrado(api.desfazerPulo(a, recorrenciaDeB, proximo));

        assertThat(api.previstos(b, proximo))
                .bodyJson()
                .extractingPath("$.doMes[0].situacao")
                .isEqualTo("PULADO");
    }

    @Test
    void aNaoAjustaADataDeB() {
        naoEncontrado(api.ajustarData(a, recorrenciaDeB, proximo, proximo.atDay(20)));
        naoEncontrado(api.ajustarData(a, recorrenciaDeB, proximo, null));

        previstoDeBContinuaPendente();
    }
}
