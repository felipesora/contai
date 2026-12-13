package br.com.contai.api.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * O cookie XSRF-TOKEN precisa existir antes do login (ADR 0018). Fica numa classe à parte, com
 * contexto novo: o .with(csrf()) do spring-security-test, usado nos outros testes, troca o
 * repositório de CSRF do contexto compartilhado por um de teste, que não grava o cookie.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CsrfCookieTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void endpointCsrfCriaCookieXsrfTokenLegivelPeloFrontendAntesDoLogin() {
        MvcTestResult resultado = mvc.get().uri("/api/auth/csrf").exchange();

        assertThat(resultado).hasStatus(204);
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("XSRF-TOKEN=").doesNotContain("HttpOnly"));
    }
}
