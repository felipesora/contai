package br.com.contai.api.usuario;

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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Escrita de quem está logado sem o X-XSRF-TOKEN é recusada (ADR 0008 e 0018). O access token vem num cookie, que o
 * navegador manda sozinho, então o cookie de sessão não pode dispensar o CSRF. Os outros testes mandam sempre o
 * token; este é o que confere a falta dele.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CsrfComSessaoIntegracaoTest {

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
    UsuarioLogado usuario;
    UUID conta;
    UUID despesa;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        conta = api.conta(usuario, "100.00");
        despesa = api.despesa(usuario, conta, calendario.hoje());
    }

    /** Com o cookie de sessão e sem o token CSRF. */
    private MvcTestResult semCsrf(MockMvcRequestBuilder requisicao, String json) {
        return requisicao
                .cookie(usuario.sessao().access())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }

    private static void acessoNegado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(403).bodyJson().extractingPath("$.erro").isEqualTo("ACESSO_NEGADO");
    }

    @Test
    void postSemCsrfERecusado() {
        acessoNegado(semCsrf(mvc.post().uri("/api/contas"), """
                {"nome":"Invasora","tipo":"CORRENTE","saldoDeHoje":"0.00"}"""));

        assertThat(api.listarContas(usuario))
                .bodyJson()
                .extractingPath("$[?(@.nome == 'Invasora')]")
                .asArray()
                .isEmpty();
    }

    @Test
    void putSemCsrfERecusado() {
        acessoNegado(semCsrf(mvc.put().uri("/api/lancamentos/{id}", despesa), """
                {"valor":"-99.00","data":"%s","descricao":"Invadida"}""".formatted(calendario.hoje())));

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("90.00");
    }

    @Test
    void patchSemCsrfERecusado() {
        UUID mercado = api.categoriaChamada(usuario, "Mercado", "DESPESA");

        acessoNegado(semCsrf(mvc.patch().uri("/api/lancamentos/{id}/categoria", despesa), """
                {"categoriaId":"%s"}""".formatted(mercado)));

        assertThat(api.listarLancamentos(usuario, conta, YearMonth.from(calendario.hoje())))
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'DESPESA')].categoria")
                .asArray()
                .containsExactly((Object) null);
    }

    @Test
    void deleteSemCsrfERecusado() {
        acessoNegado(semCsrf(mvc.delete().uri("/api/lancamentos/{id}", despesa), ""));

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("90.00");
    }

    @Test
    void leituraNaoPrecisaDeCsrf() {
        assertThat(mvc.get().uri("/api/contas").cookie(usuario.sessao().access()))
                .hasStatusOk();
    }
}
