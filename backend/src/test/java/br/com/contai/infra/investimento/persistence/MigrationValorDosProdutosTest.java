package br.com.contai.infra.investimento.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import java.math.BigDecimal;
import java.time.LocalDate;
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

/** Constraints da V8 contra o Postgres do Testcontainers, com SQL direto: o que se testa aqui é o banco. */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationValorDosProdutosTest {

    private static final LocalDate DIA_20 = LocalDate.of(2026, 12, 20);

    @Autowired
    JdbcTemplate jdbc;

    private UUID ana;
    private UUID bia;
    private UUID cdb;

    @BeforeEach
    void criarUsuariosEProduto() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
        cdb = produto(ana);
    }

    private UUID usuario(String email) {
        return jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES (?, 'Teste', '{noop}x') RETURNING id",
                UUID.class,
                email);
    }

    private UUID produto(UUID userId) {
        return jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, produto, saldo_informado, data_referencia)
                VALUES (?, 'CDB', 'INVESTIMENTO', 'CDB', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId);
    }

    private void informar(UUID userId, UUID contaId, String valor, LocalDate data) {
        jdbc.update(
                "INSERT INTO valor_produto (user_id, conta_id, valor, data) VALUES (?, ?, ?, ?)",
                userId,
                contaId,
                new BigDecimal(valor),
                data);
    }

    private int quantos() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM valor_produto", Integer.class);
    }

    @Test
    void aceitaZeroEUmValorPorDiaEmCadaProduto() {
        informar(ana, cdb, "0.00", DIA_20);
        informar(ana, cdb, "10.00", DIA_20.plusDays(1));
        informar(ana, produto(ana), "10.00", DIA_20);

        assertThat(quantos()).isEqualTo(3);
    }

    @Test
    void recusaValorNegativo() {
        assertThatThrownBy(() -> informar(ana, cdb, "-0.01", DIA_20))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaDoisValoresDoMesmoProdutoNoMesmoDia() {
        informar(ana, cdb, "10.00", DIA_20);

        assertThatThrownBy(() -> informar(ana, cdb, "20.00", DIA_20))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaValorDeUmUsuarioNaContaDeOutro() {
        assertThatThrownBy(() -> informar(bia, cdb, "10.00", DIA_20))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void excluirAContaApagaSoOsValoresDela() {
        informar(ana, cdb, "10.00", DIA_20);
        informar(ana, produto(ana), "10.00", DIA_20);

        jdbc.update("DELETE FROM conta WHERE id = ?", cdb);

        assertThat(quantos()).isEqualTo(1);
    }

    @Test
    void excluirOUsuarioApagaOsValoresDele() {
        informar(ana, cdb, "10.00", DIA_20);
        informar(bia, produto(bia), "10.00", DIA_20);

        jdbc.update("DELETE FROM usuario WHERE id = ?", ana);

        assertThat(jdbc.queryForList("SELECT user_id FROM valor_produto", UUID.class))
                .containsExactly(bia);
    }
}
