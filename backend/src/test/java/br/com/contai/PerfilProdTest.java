package br.com.contai;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.infra.shared.security.JwtCurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Critério de pronto da issue #62: a aplicação sobe no perfil prod. Antes, ela falhava porque nada
 * implementava CurrentUser fora de dev e test. O datasource vem do Testcontainers; as variáveis de
 * produção entram como propriedades falsas.
 */
@SpringBootTest(
        properties = {
            // Só para resolver os placeholders do application-prod; o @ServiceConnection sobrepõe a conexão
            "DB_URL=jdbc:postgresql://ignorado/contai",
            "DB_APP_USER=ignorado",
            "DB_APP_PASSWORD=ignorado",
            "contai.jwt.secret=dGVzdGUtdGVzdGUtdGVzdGUtdGVzdGUtdGVzdGUtdGVzdGUtdGVzdGU=",
            "contai.admin.email=admin-prod@teste.local",
            "contai.admin.senha-inicial=senha-admin-prod-123"
        })
@ActiveProfiles("prod")
@Import(TestcontainersConfiguration.class)
class PerfilProdTest {

    @Autowired
    CurrentUser currentUser;

    @Test
    void sobeNoPerfilProdComOCurrentUserDoJwt() {
        assertThat(currentUser).isInstanceOf(JwtCurrentUser.class);
    }
}
