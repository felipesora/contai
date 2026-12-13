package br.com.contai.infra.usuario.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.ContaiApplication;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A aplicação se recusa a subir quando não existe ADMIN e não dá para criar o primeiro (ADR 0018,
 * issue #63). Sem ADMIN, ninguém aprovaria cadastros: melhor falhar na subida do que rodar quebrada.
 *
 * <p>Não usa @SpringBootTest: o que se testa é justamente a subida falhar, então cada teste sobe a
 * aplicação com o SpringApplicationBuilder e espera a exceção. A regra só dispara quando não existe
 * nenhum ADMIN, então o banco é um container próprio, onde nenhuma subida consegue criar um. Os dados
 * vão como argumentos de linha de comando, que têm prioridade sobre o application-test.properties.
 */
class AdminInicialFalhaNaSubidaTest {

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @BeforeAll
    static void subirBanco() {
        BANCO.start();
        // Migra antes, para o teste poder inserir um usuário comum antes de a aplicação subir
        Flyway.configure()
                .dataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void naoSobeSemAdminComAsVariaveisVazias() {
        assertThatThrownBy(() -> subirAplicacao("", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL ou ADMIN_INITIAL_PASSWORD está vazio");
    }

    @Test
    void naoSobeComOAdminEmailDeUmUsuarioComumENaoPromoveAConta() throws SQLException {
        String email = "comum-" + UUID.randomUUID() + "@teste.local";
        inserirUsuarioComum(email);

        // Com maiúsculas, para garantir que a comparação normaliza o e-mail
        assertThatThrownBy(() -> subirAplicacao(email.toUpperCase(), "senha-admin-teste-123"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pertence a um usuário que não é ADMIN");

        assertThat(papelDe(email)).isEqualTo("USUARIO");
    }

    @Test
    void naoSobeComASenhaInicialForaDasRegras() {
        assertThatThrownBy(() -> subirAplicacao("admin-" + UUID.randomUUID() + "@teste.local", "curta"))
                // A IllegalStateException embrulha a RegraDeNegocioException, que vira a causa raiz
                .hasStackTraceContaining("ADMIN_INITIAL_PASSWORD inválida")
                .hasStackTraceContaining("no mínimo 10 caracteres");
    }

    // ---------- auxiliares ----------

    private static void subirAplicacao(String adminEmail, String adminSenha) {
        try (ConfigurableApplicationContext ignorado = new SpringApplicationBuilder(ContaiApplication.class)
                .profiles("test")
                .run(
                        "--spring.datasource.url=" + BANCO.getJdbcUrl(),
                        "--spring.datasource.username=" + BANCO.getUsername(),
                        "--spring.datasource.password=" + BANCO.getPassword(),
                        "--server.port=0",
                        "--contai.admin.email=" + adminEmail,
                        "--contai.admin.senha-inicial=" + adminSenha)) {
            // Se chegou aqui, a aplicação subiu: o assertThatThrownBy do teste é que falha
        }
    }

    private static Connection conectar() throws SQLException {
        return DriverManager.getConnection(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword());
    }

    private static void inserirUsuarioComum(String email) throws SQLException {
        try (Connection conexao = conectar();
                PreparedStatement insert = conexao.prepareStatement(
                        "INSERT INTO usuario (email, nome, hash_senha) VALUES (?, 'Pessoa Comum', '{noop}x')")) {
            insert.setString(1, email);
            insert.executeUpdate(); // papel e situação ficam nos padrões: USUARIO, PENDENTE
        }
    }

    private static String papelDe(String email) throws SQLException {
        try (Connection conexao = conectar();
                PreparedStatement select = conexao.prepareStatement("SELECT papel FROM usuario WHERE email = ?")) {
            select.setString(1, email);
            try (ResultSet resultado = select.executeQuery()) {
                assertThat(resultado.next()).isTrue();
                return resultado.getString(1);
            }
        }
    }
}
