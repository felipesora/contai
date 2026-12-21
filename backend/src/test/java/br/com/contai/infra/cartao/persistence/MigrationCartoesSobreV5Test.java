package br.com.contai.infra.cartao.persistence;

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
 * A V6 sobe num banco que já tem dados da V5 e não muda nada deles (ADR 0027): as constraints trocadas em lancamento,
 * recorrencia e recorrencia_ocorrencia precisam valer para as linhas que já existiam.
 *
 * <p>Tem um container próprio, migrado à mão pelo Flyway, pelo mesmo motivo de
 * {@code MigrationRecorrenciasSobreV4Test}.
 */
class MigrationCartoesSobreV5Test {

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    private static JdbcTemplate jdbc;
    private static UUID ana;
    private static UUID conta;
    private static UUID aluguel;

    @BeforeAll
    static void migrarComDadosNaV5() {
        BANCO.start();
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword()));

        migrarAte("5");

        ana = jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES ('ana@teste.local', 'Ana', '{noop}x') RETURNING id",
                UUID.class);
        conta = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, ana);
        jdbc.update("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data, transferencia_id)
                SELECT c.user_id, c.id, l.tipo, l.valor, l.data, l.transferencia_id
                FROM conta c
                CROSS JOIN (VALUES
                    ('RECEITA', 4000.00, DATE '2026-12-05', NULL),
                    ('SALDO_INICIAL', 0.00, DATE '2026-12-01', NULL),
                    ('TRANSFERENCIA', -500.00, DATE '2026-12-06', gen_random_uuid())
                ) AS l (tipo, valor, data, transferencia_id)
                WHERE c.id = ?
                """, conta);
        UUID lancamentoDoAluguel = jdbc.queryForObject("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data)
                VALUES (?, ?, 'DESPESA', -1500.00, DATE '2026-12-10') RETURNING id
                """, UUID.class, ana, conta);
        aluguel = jdbc.queryForObject("""
                INSERT INTO recorrencia (user_id, conta_id, nome, tipo, valor, frequencia,
                                         regra_tipo, regra_numero, inicio)
                VALUES (?, ?, 'Aluguel', 'DESPESA', -1500.00, 'MENSAL', 'DIA_FIXO', 10, DATE '2026-12-01')
                RETURNING id
                """, UUID.class, ana, conta);
        jdbc.update("""
                INSERT INTO recorrencia_ocorrencia (user_id, recorrencia_id, mes_referencia, lancamento_id)
                VALUES (?, ?, DATE '2026-12-01', ?)
                """, ana, aluguel, lancamentoDoAluguel);
        jdbc.update("""
                INSERT INTO recorrencia_ocorrencia (user_id, recorrencia_id, mes_referencia, pulada)
                VALUES (?, ?, DATE '2027-01-01', true)
                """, ana, aluguel);

        migrarAte("latest");
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void lancamentosDaV5ContinuamIguais() {
        assertThat(contar("SELECT COUNT(*) FROM lancamento")).isEqualTo(4);
        BigDecimal saldo = jdbc.queryForObject("SELECT SUM(valor) FROM lancamento", BigDecimal.class);
        assertThat(saldo).isEqualByComparingTo("2000.00");
    }

    @Test
    void recorrenciaDaV5ContinuaNaContaESemCartao() {
        Map<String, Object> linha = jdbc.queryForMap("SELECT * FROM recorrencia WHERE id = ?", aluguel);

        assertThat(linha.get("conta_id")).isEqualTo(conta);
        assertThat(linha.get("cartao_id")).isNull();
    }

    @Test
    void ocorrenciasDaV5ContinuamConfirmadaEPulada() {
        String semCompra = "SELECT COUNT(*) FROM recorrencia_ocorrencia WHERE compra_id IS NULL AND ";

        assertThat(contar(semCompra + "lancamento_id IS NOT NULL")).isEqualTo(1);
        assertThat(contar(semCompra + "pulada")).isEqualTo(1);
    }

    private static int contar(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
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
