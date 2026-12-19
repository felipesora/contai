package br.com.contai.api.recorrencia;

import static br.com.contai.api.support.ApiFinanceira.corpo;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Isolamento entre usuários (ADR 0010, issue #154): A não confirma, encerra nem exclui recorrência de B, e não
 * confirma a própria recorrência numa conta de B. A resposta é 404, e nada de B muda.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoConfirmarPrevistoIntegracaoTest {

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
    LocalDate hoje;
    YearMonth mesAtual;
    UUID contaDeA;
    UUID contaDeB;
    UUID recorrenciaDeA;
    UUID recorrenciaDeB;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
        contaDeA = api.conta(a, "100.00");
        contaDeB = api.conta(b, "100.00");
        recorrenciaDeA = api.salario(a, contaDeA, null, mesAtual);
        recorrenciaDeB = api.salario(b, contaDeB, null, mesAtual);
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    @Test
    void aNaoConfirmaRecorrenciaDeB() {
        naoEncontrado(api.confirmar(a, recorrenciaDeB, mesAtual, "4000.00", hoje, contaDeA, false));
        naoEncontrado(api.confirmar(a, recorrenciaDeB, mesAtual, "4000.00", hoje, contaDeB, false));

        assertThat(api.saldoAtual(a, contaDeA)).isEqualTo("100.00");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
        assertThat(api.previstos(b, mesAtual))
                .bodyJson()
                .extractingPath("$.doMes[?(@.situacao == 'CONFIRMADO')]")
                .asArray()
                .isEmpty();
    }

    @Test
    void aNaoConfirmaNaContaDeB() {
        naoEncontrado(api.confirmar(a, recorrenciaDeA, mesAtual, "4000.00", hoje, contaDeB, false));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
        assertThat(api.confirmar(a, recorrenciaDeA, mesAtual, "4000.00", hoje, contaDeA, false))
                .hasStatus(201);
    }

    @Test
    void aNaoEncerraRecorrenciaDeB() {
        naoEncontrado(api.encerrar(a, recorrenciaDeB, mesAtual));

        assertThat(api.listarRecorrencias(b))
                .bodyJson()
                .extractingPath("$[0].fim")
                .isNull();
    }

    @Test
    void aNaoExcluiRecorrenciaDeB() {
        naoEncontrado(api.excluirRecorrencia(a, recorrenciaDeB));

        List<String> ids = JsonPath.read(corpo(api.listarRecorrencias(b)), "$[*].id");
        assertThat(ids).containsExactly(recorrenciaDeB.toString());
    }
}
