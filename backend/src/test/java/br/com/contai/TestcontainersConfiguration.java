package br.com.contai;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Sobe um Postgres descartável para os testes, no lugar dos Dev Services do Quarkus.
 *
 * <p>{@code @ServiceConnection} faz o Spring apontar o datasource para o container sozinho, sem precisar de
 * {@code DB_URL}. Usa a mesma imagem do compose (com pgvector), declarada como compatível com {@code postgres}
 * porque o Testcontainers só aceita, por padrão, a imagem oficial.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(
                DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));
    }
}
