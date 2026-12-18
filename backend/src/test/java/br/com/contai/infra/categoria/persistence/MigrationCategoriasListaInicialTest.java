package br.com.contai.infra.categoria.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.categoria.model.CategoriasIniciais;
import br.com.contai.domain.categoria.model.TipoCategoria;
import java.math.BigDecimal;
import java.util.List;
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
 * A V4 cria a lista inicial de categorias para quem já tinha sido aprovado (ADR 0024) e preserva os dados da V3.
 * A lista esperada vem de {@link CategoriasIniciais}, a mesma que a aplicação grava na aprovação: se a V4 e o
 * Java ficarem diferentes, este teste falha.
 *
 * <p>Não usa @JdbcTest: o banco precisa parar na V3, receber os usuários e só então migrar para a V4. Por isso
 * tem um container próprio, migrado à mão pelo Flyway, como em {@code AdminInicialFalhaNaSubidaTest}.
 */
class MigrationCategoriasListaInicialTest {

    private static final PostgreSQLContainer BANCO = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    private static final List<String> DESPESAS = CategoriasIniciais.NOMES.get(TipoCategoria.DESPESA);
    private static final List<String> RECEITAS = CategoriasIniciais.NOMES.get(TipoCategoria.RECEITA);

    private static JdbcTemplate jdbc;
    private static UUID aprovado;
    private static UUID bloqueadoJaAprovado;
    private static UUID pendente;
    private static UUID lancamentoDaV3;

    @BeforeAll
    static void migrarComUsuariosNaV3() {
        BANCO.start();
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword()));

        migrarAte("3");

        aprovado = criarUsuario("aprovado@teste.local", "APROVADO", true);
        bloqueadoJaAprovado = criarUsuario("bloqueado@teste.local", "BLOQUEADO", true);
        pendente = criarUsuario("pendente@teste.local", "PENDENTE", false);
        lancamentoDaV3 = criarContaComLancamento(aprovado);

        migrarAte("latest");
    }

    @AfterAll
    static void pararBanco() {
        BANCO.stop();
    }

    @Test
    void usuarioAprovadoRecebeAListaInicial() {
        assertThat(nomesDe(aprovado, "DESPESA")).containsExactlyInAnyOrderElementsOf(DESPESAS);
        assertThat(nomesDe(aprovado, "RECEITA")).containsExactlyInAnyOrderElementsOf(RECEITAS);
    }

    @Test
    void usuarioBloqueadoQueJaFoiAprovadoRecebeAListaInicial() {
        assertThat(nomesDe(bloqueadoJaAprovado, "DESPESA")).containsExactlyInAnyOrderElementsOf(DESPESAS);
        assertThat(nomesDe(bloqueadoJaAprovado, "RECEITA")).containsExactlyInAnyOrderElementsOf(RECEITAS);
    }

    @Test
    void usuarioPendenteNaoRecebeCategorias() {
        assertThat(nomesDe(pendente, "DESPESA")).isEmpty();
        assertThat(nomesDe(pendente, "RECEITA")).isEmpty();
    }

    @Test
    void listaInicialNasceSemArquivadas() {
        Integer arquivadas = jdbc.queryForObject("SELECT COUNT(*) FROM categoria WHERE arquivada", Integer.class);

        assertThat(arquivadas).isZero();
    }

    @Test
    void lancamentoDaV3ContinuaIgualESemCategoria() {
        Map<String, Object> lancamento =
                jdbc.queryForMap("SELECT valor, categoria_id FROM lancamento WHERE id = ?", lancamentoDaV3);

        assertThat((BigDecimal) lancamento.get("valor")).isEqualByComparingTo("-80.00");
        assertThat(lancamento.get("categoria_id")).isNull();
    }

    // ---------- auxiliares ----------

    private static void migrarAte(String versao) {
        Flyway.configure()
                .dataSource(BANCO.getJdbcUrl(), BANCO.getUsername(), BANCO.getPassword())
                .locations("classpath:db/migration")
                .target(versao)
                .load()
                .migrate();
    }

    private static UUID criarUsuario(String email, String situacao, boolean jaAprovado) {
        return jdbc.queryForObject("""
                INSERT INTO usuario (email, nome, hash_senha, situacao, aprovado_em)
                VALUES (?, ?, '{noop}x', ?, CASE WHEN ?::boolean THEN now() END) RETURNING id
                """, UUID.class, email, email, situacao, jaAprovado);
    }

    private static UUID criarContaComLancamento(UUID userId) {
        UUID conta = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId);
        return jdbc.queryForObject("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data)
                VALUES (?, ?, 'DESPESA', -80.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId, conta);
    }

    private static List<String> nomesDe(UUID userId, String tipo) {
        return jdbc.queryForList(
                "SELECT nome FROM categoria WHERE user_id = ? AND tipo = ?", String.class, userId, tipo);
    }
}
