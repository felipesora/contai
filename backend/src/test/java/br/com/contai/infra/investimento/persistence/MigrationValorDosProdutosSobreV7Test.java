package br.com.contai.infra.investimento.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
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
 * A V8 sobe num banco que já tem investimentos da V7 e não muda nada deles: não há conversão (ADR 0030). Tem um
 * container próprio, migrado à mão, pelo mesmo motivo de {@code MigrationCartoesSobreV5Test}.
 */
class MigrationValorDosProdutosSobreV7Test {

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    private static JdbcTemplate jdbc;
    private static List<String> antes;

    @BeforeAll
    static void migrarComInvestimentoNaV7() {
        BANCO.start();
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword()));

        migrarAte("7");

        UUID ana = jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES ('ana@teste.local', 'Ana', '{noop}x') RETURNING id",
                UUID.class);
        UUID cdb = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, produto, saldo_informado, data_referencia)
                VALUES (?, 'CDB', 'INVESTIMENTO', 'CDB', 6000.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, ana);
        jdbc.update("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data)
                VALUES (?, ?, 'SALDO_INICIAL', 5900.00, DATE '2026-12-01'), (?, ?, 'RECEITA', 100.00, DATE '2026-12-05')
                """, ana, cdb, ana, cdb);
        antes = contasELancamentos();

        migrarAte("8");
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void investimentosDaV7ContinuamIguaisESemValorInformado() {
        assertThat(antes).hasSize(3);
        assertThat(contasELancamentos()).isEqualTo(antes);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM valor_produto", Integer.class))
                .isZero();
    }

    private static List<String> contasELancamentos() {
        return jdbc.queryForList("""
                SELECT to_jsonb(c)::text AS linha FROM conta c
                UNION ALL SELECT to_jsonb(l)::text FROM lancamento l
                ORDER BY linha
                """, String.class);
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
