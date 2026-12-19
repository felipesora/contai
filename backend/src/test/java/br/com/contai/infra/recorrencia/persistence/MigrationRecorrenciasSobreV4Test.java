package br.com.contai.infra.recorrencia.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A V5 sobe num banco que já tem dados da V4 e não muda nada deles (ADR 0026): a UNIQUE (id, user_id) nova em
 * lancamento vale para as linhas que já existiam, e elas podem ser ligadas a uma ocorrência.
 *
 * <p>Não usa @JdbcTest: o banco precisa parar na V4, receber os dados e só então migrar. Por isso tem um container
 * próprio, migrado à mão pelo Flyway, como em {@code MigrationCategoriasListaInicialTest}.
 */
class MigrationRecorrenciasSobreV4Test {

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    private static JdbcTemplate jdbc;
    private static UUID ana;
    private static UUID conta;
    private static UUID salario;
    private static UUID lancamentoDaV4;

    @BeforeAll
    static void migrarComDadosNaV4() {
        BANCO.start();
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword()));

        migrarAte("4");

        ana = jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES ('ana@teste.local', 'Ana', '{noop}x') RETURNING id",
                UUID.class);
        conta = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, ana);
        salario = jdbc.queryForObject(
                "INSERT INTO categoria (user_id, tipo, nome) VALUES (?, 'RECEITA', 'Salário') RETURNING id",
                UUID.class,
                ana);
        lancamentoDaV4 = jdbc.queryForObject("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data, categoria_id)
                VALUES (?, ?, 'RECEITA', 4000.00, DATE '2026-12-05', ?) RETURNING id
                """, UUID.class, ana, conta, salario);

        migrarAte("latest");
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void lancamentoDaV4ContinuaIgual() {
        Map<String, Object> lancamento =
                jdbc.queryForMap("SELECT valor, categoria_id FROM lancamento WHERE id = ?", lancamentoDaV4);

        assertThat((BigDecimal) lancamento.get("valor")).isEqualByComparingTo("4000.00");
        assertThat(lancamento.get("categoria_id")).isEqualTo(salario);
    }

    @Test
    void lancamentoDaV4PodeSerLigadoAUmaOcorrencia() {
        UUID recorrencia = jdbc.queryForObject("""
                INSERT INTO recorrencia (user_id, conta_id, categoria_id, nome, tipo, valor, frequencia,
                                         regra_tipo, regra_numero, inicio)
                VALUES (?, ?, ?, 'Salário', 'RECEITA', 4000.00, 'MENSAL', 'DIA_UTIL', 5, DATE '2026-12-01')
                RETURNING id
                """, UUID.class, ana, conta, salario);

        jdbc.update("""
                INSERT INTO recorrencia_ocorrencia (user_id, recorrencia_id, mes_referencia, lancamento_id)
                VALUES (?, ?, DATE '2026-12-01', ?)
                """, ana, recorrencia, lancamentoDaV4);

        Integer ocorrencias = jdbc.queryForObject(
                "SELECT COUNT(*) FROM recorrencia_ocorrencia WHERE lancamento_id = ?", Integer.class, lancamentoDaV4);
        assertThat(ocorrencias).isEqualTo(1);
    }

    private static void migrarAte(String versao) {
        Flyway.configure()
                .dataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword())
                .locations("classpath:db/migration")
                .target(versao)
                .load()
                .migrate();
    }
}
