package br.com.contai.infra.cartao.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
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
 * A V7 sobe num banco que já tem compras da V6 e não muda nada delas (ADR 0027). Tem um container próprio, migrado à
 * mão, pelo mesmo motivo de {@code MigrationCartoesSobreV5Test}.
 */
class MigrationParcelasAnterioresSobreV6Test {

    /** Como a versão anterior da API grava: sem a coluna nova. */
    private static final String INSERIR = """
            INSERT INTO compra (user_id, cartao_id, tipo, valor, parcelas, data, descricao, primeira_fatura, ultima_fatura)
            SELECT user_id, id, ?, ?, ?, DATE '2026-12-14', ?, primeira_fatura,
                   (primeira_fatura + make_interval(months => ? - 1))::date
            FROM cartao
            """;

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    private static JdbcTemplate jdbc;
    private static List<String> antes;

    @BeforeAll
    static void migrarComComprasNaV6() {
        BANCO.start();
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword()));

        migrarAte("6");

        UUID ana = jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES ('ana@teste.local', 'Ana', '{noop}x') RETURNING id",
                UUID.class);
        UUID conta = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, ana);
        jdbc.update("""
                INSERT INTO cartao (user_id, nome, conta_id, fechamento_tipo, fechamento_numero,
                                    vencimento_tipo, vencimento_numero, primeira_fatura)
                VALUES (?, 'Nubank', ?, 'DIA_FIXO', 5, 'DIA_FIXO', 10, DATE '2027-01-01')
                """, ana, conta);
        inserir("COMPRA", "-80.00", 1, "Mercado");
        inserir("COMPRA", "-400.00", 2, "Violão");
        inserir("COMPRA", "-4800.00", 48, "Geladeira");
        inserir("ESTORNO", "30.00", 1, "Devolução");
        antes = compras();

        migrarAte("7");
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void comprasDaV6ContinuamIguaisESemAnteriores() {
        assertThat(antes).hasSize(4);
        assertThat(compras()).containsAll(antes);
        assertThat(jdbc.queryForList("SELECT DISTINCT parcelas_anteriores FROM compra", Integer.class))
                .containsExactly(0);
    }

    @Test
    void aVersaoAnteriorDaApiContinuaGravando() {
        inserir("COMPRA", "-90.00", 3, "Depois da V7");

        String sql = "SELECT parcelas_anteriores FROM compra WHERE descricao = 'Depois da V7'";
        assertThat(jdbc.queryForObject(sql, Integer.class)).isZero();
    }

    private static void inserir(String tipo, String valor, int parcelas, String descricao) {
        jdbc.update(INSERIR, tipo, new BigDecimal(valor), parcelas, descricao, parcelas);
    }

    private static List<String> compras() {
        return jdbc.queryForList(
                "SELECT (to_jsonb(c) - 'parcelas_anteriores')::text FROM compra c ORDER BY valor", String.class);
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
