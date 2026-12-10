package br.com.contai;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.shared.port.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Sobe a aplicação inteira contra o Postgres do Testcontainers (migrations aplicadas no startup). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class HealthTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    CurrentUser currentUser;

    @Test
    void healthRespondeUp() {
        assertThat(mvc.get().uri("/actuator/health"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
    }

    @Test
    void currentUserRetornaUsuarioFixo() {
        assertThat(currentUser.id()).hasToString("00000000-0000-0000-0000-000000000001");
    }
}
