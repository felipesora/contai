package br.com.contai.infra.conta.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Constraints da V3 (contas e lançamentos) contra o Postgres do Testcontainers. Usa SQL direto porque ainda
 * não existem entidades de conta e lançamento: o que se testa aqui é o banco, não o domínio.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationContasELancamentosTest {

    @Autowired
    JdbcTemplate jdbc;

    private UUID ana;
    private UUID bia;
    private UUID contaDaAna;

    @BeforeEach
    void criarUsuariosEConta() {
        ana = criarUsuario("ana@exemplo.com");
        bia = criarUsuario("bia@exemplo.com");
        contaDaAna = criarConta(ana, "CORRENTE", null);
    }

    private UUID criarUsuario(String email) {
        return jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES (?, ?, '{noop}x') RETURNING id",
                UUID.class,
                email,
                email);
    }

    private UUID criarConta(UUID userId, String tipo, String produto) {
        return jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, produto, saldo_informado, data_referencia)
                VALUES (?, 'Conta', ?, ?, 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId, tipo, produto);
    }

    private void lancar(UUID userId, UUID contaId, String tipo, String valor, UUID transferenciaId) {
        jdbc.update("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data, transferencia_id)
                VALUES (?, ?, ?, ?, DATE '2026-12-14', ?)
                """, userId, contaId, tipo, new BigDecimal(valor), transferenciaId);
    }

    private void lancar(String tipo, String valor) {
        lancar(ana, contaDaAna, tipo, valor, null);
    }

    @Test
    void aceitaLancamentosComOSinalCertoEOSaldoEASomaDosValores() {
        lancar("SALDO_INICIAL", "-50.00");
        lancar("RECEITA", "4000.00");
        lancar("DESPESA", "-120.35");
        lancar(ana, contaDaAna, "TRANSFERENCIA", "-500.00", UUID.randomUUID());

        BigDecimal saldo = jdbc.queryForObject(
                "SELECT SUM(valor) FROM lancamento WHERE conta_id = ?", BigDecimal.class, contaDaAna);

        assertThat(saldo).isEqualByComparingTo("3329.65");
    }

    // Um caso por execução: no Postgres, um comando recusado aborta a transação do teste
    @ParameterizedTest(name = "{0} de {1}")
    @CsvSource({"RECEITA, -10.00", "RECEITA, 0.00", "DESPESA, 10.00", "DESPESA, 0.00"})
    void recusaReceitaOuDespesaComSinalErrado(String tipo, String valor) {
        assertThatThrownBy(() -> lancar(tipo, valor)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaTransferenciaDeValorZero() {
        assertThatThrownBy(() -> lancar(ana, contaDaAna, "TRANSFERENCIA", "0.00", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aceitaSaldoInicialZero() {
        lancar("SALDO_INICIAL", "0.00");

        assertThat(contarLancamentos()).isEqualTo(1);
    }

    @Test
    void recusaSegundoSaldoInicialNaMesmaConta() {
        lancar("SALDO_INICIAL", "100.00");

        assertThatThrownBy(() -> lancar("SALDO_INICIAL", "200.00")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aceitaUmSaldoInicialEmCadaConta() {
        UUID outraConta = criarConta(ana, "POUPANCA", null);

        lancar("SALDO_INICIAL", "100.00");
        lancar(ana, outraConta, "SALDO_INICIAL", "200.00", null);

        assertThat(contarLancamentos()).isEqualTo(2);
    }

    @Test
    void recusaTransferenciaSemTransferenciaId() {
        assertThatThrownBy(() -> lancar(ana, contaDaAna, "TRANSFERENCIA", "-500.00", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaTransferenciaIdEmLancamentoQueNaoETransferencia() {
        assertThatThrownBy(() -> lancar(ana, contaDaAna, "DESPESA", "-10.00", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaLancamentoDeUmUsuarioNaContaDeOutro() {
        assertThatThrownBy(() -> lancar(bia, contaDaAna, "DESPESA", "-10.00", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaProdutoEmContaQueNaoEDeInvestimento() {
        assertThatThrownBy(() -> criarConta(ana, "CORRENTE", "CDB"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aceitaProdutoEmContaDeInvestimento() {
        UUID investimento = criarConta(ana, "INVESTIMENTO", "CDB");

        assertThat(investimento).isNotNull();
    }

    @Test
    void recusaTipoDeContaDesconhecido() {
        assertThatThrownBy(() -> criarConta(ana, "CARTAO", null)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaTipoDeLancamentoDesconhecido() {
        assertThatThrownBy(() -> lancar("ESTORNO", "10.00")).isInstanceOf(DataIntegrityViolationException.class);
    }

    private int contarLancamentos() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM lancamento", Integer.class);
    }
}
