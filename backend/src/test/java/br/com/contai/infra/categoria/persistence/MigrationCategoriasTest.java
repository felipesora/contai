package br.com.contai.infra.categoria.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Constraints da V4 (categorias) contra o Postgres do Testcontainers (ADR 0024). Usa SQL direto porque ainda
 * não existe entidade de categoria: o que se testa aqui é o banco, não o domínio.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationCategoriasTest {

    @Autowired
    JdbcTemplate jdbc;

    private UUID ana;
    private UUID bia;
    private UUID contaDaAna;

    @BeforeEach
    void criarUsuariosEConta() {
        ana = criarUsuario("ana@exemplo.com");
        bia = criarUsuario("bia@exemplo.com");
        contaDaAna = jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, ana);
    }

    private UUID criarUsuario(String email) {
        return jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES (?, ?, '{noop}x') RETURNING id",
                UUID.class,
                email,
                email);
    }

    private UUID criarCategoria(UUID userId, String tipo, String nome, boolean arquivada) {
        return jdbc.queryForObject(
                "INSERT INTO categoria (user_id, tipo, nome, arquivada) VALUES (?, ?, ?, ?) RETURNING id",
                UUID.class,
                userId,
                tipo,
                nome,
                arquivada);
    }

    private UUID criarCategoria(UUID userId, String tipo, String nome) {
        return criarCategoria(userId, tipo, nome, false);
    }

    private void lancar(UUID userId, String tipo, String valor, UUID categoriaId) {
        UUID transferenciaId = "TRANSFERENCIA".equals(tipo) ? UUID.randomUUID() : null;
        jdbc.update("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data, transferencia_id, categoria_id)
                VALUES (?, ?, ?, ?, DATE '2026-12-14', ?, ?)
                """, userId, contaDaAna, tipo, new BigDecimal(valor), transferenciaId, categoriaId);
    }

    // ---------- nome ----------

    @Test
    void recusaNomeRepetidoNoMesmoTipoComOutraCaixa() {
        criarCategoria(ana, "DESPESA", "Mercado");

        assertThatThrownBy(() -> criarCategoria(ana, "DESPESA", "MERCADO"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaNomeRepetidoDeUmaCategoriaArquivada() {
        criarCategoria(ana, "DESPESA", "Mercado", true);

        assertThatThrownBy(() -> criarCategoria(ana, "DESPESA", "mercado"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aceitaOMesmoNomeEmTiposDiferentes() {
        criarCategoria(ana, "DESPESA", "Presentes");
        criarCategoria(ana, "RECEITA", "Presentes");

        assertThat(contar("categoria")).isEqualTo(2);
    }

    @Test
    void aceitaOMesmoNomeEmUsuariosDiferentes() {
        criarCategoria(ana, "DESPESA", "Mercado");
        criarCategoria(bia, "DESPESA", "Mercado");

        assertThat(contar("categoria")).isEqualTo(2);
    }

    @Test
    void recusaTipoDeCategoriaDesconhecido() {
        assertThatThrownBy(() -> criarCategoria(ana, "TRANSFERENCIA", "Entre contas"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- categoria no lançamento ----------

    @Test
    void aceitaLancamentoComCategoriaDoMesmoUsuarioEDoMesmoTipo() {
        UUID mercado = criarCategoria(ana, "DESPESA", "Mercado");
        UUID salario = criarCategoria(ana, "RECEITA", "Salário");

        lancar(ana, "DESPESA", "-80.00", mercado);
        lancar(ana, "RECEITA", "4000.00", salario);

        assertThat(contar("lancamento")).isEqualTo(2);
    }

    @Test
    void aceitaLancamentoSemCategoria() {
        lancar(ana, "DESPESA", "-80.00", null);
        lancar(ana, "RECEITA", "4000.00", null);
        lancar(ana, "TRANSFERENCIA", "-500.00", null);
        lancar(ana, "SALDO_INICIAL", "100.00", null);

        assertThat(contar("lancamento")).isEqualTo(4);
    }

    @Test
    void recusaCategoriaDeOutroUsuario() {
        UUID mercadoDaBia = criarCategoria(bia, "DESPESA", "Mercado");

        assertThatThrownBy(() -> lancar(ana, "DESPESA", "-80.00", mercadoDaBia))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaDeTipoDiferenteDoLancamento() {
        UUID mercado = criarCategoria(ana, "DESPESA", "Mercado");

        assertThatThrownBy(() -> lancar(ana, "RECEITA", "80.00", mercado))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaEmTransferencia() {
        UUID mercado = criarCategoria(ana, "DESPESA", "Mercado");

        assertThatThrownBy(() -> lancar(ana, "TRANSFERENCIA", "-500.00", mercado))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaEmSaldoInicial() {
        UUID salario = criarCategoria(ana, "RECEITA", "Salário");

        assertThatThrownBy(() -> lancar(ana, "SALDO_INICIAL", "100.00", salario))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaInexistente() {
        assertThatThrownBy(() -> lancar(ana, "DESPESA", "-80.00", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- exclusão do usuário ----------

    @Test
    void excluirUsuarioApagaAsCategoriasEOsLancamentosDele() {
        UUID mercado = criarCategoria(ana, "DESPESA", "Mercado");
        lancar(ana, "DESPESA", "-80.00", mercado);
        lancar(ana, "DESPESA", "-20.00", null);
        criarCategoria(bia, "DESPESA", "Mercado");

        jdbc.update("DELETE FROM usuario WHERE id = ?", ana);

        assertThat(contarDoUsuario("categoria", ana)).isZero();
        assertThat(contarDoUsuario("lancamento", ana)).isZero();
        assertThat(contarDoUsuario("categoria", bia)).isEqualTo(1);
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class);
    }

    private int contarDoUsuario(String tabela, UUID userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE user_id = ?", Integer.class, userId);
    }
}
