package br.com.contai.infra.recorrencia.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Map;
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
 * Constraints da V5 (recorrências) contra o Postgres do Testcontainers (ADR 0026). Usa SQL direto porque ainda
 * não existe entidade de recorrência: o que se testa aqui é o banco, não o domínio.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationRecorrenciasTest {

    private static final LocalDate JANEIRO = LocalDate.of(2027, 1, 1);

    @Autowired
    JdbcTemplate jdbc;

    private UUID ana;
    private UUID bia;
    private UUID contaDaAna;

    @BeforeEach
    void criarUsuariosEConta() {
        ana = criarUsuario("ana@exemplo.com");
        bia = criarUsuario("bia@exemplo.com");
        contaDaAna = criarConta(ana);
    }

    // ---------- tipo e valor ----------

    @Test
    void aceitaReceitaPositivaEDespesaNegativa() {
        recorrencia().tipo("RECEITA").valor("4000.00").inserir();
        recorrencia().tipo("DESPESA").valor("-1500.00").inserir();

        assertThat(contar("recorrencia")).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource({"RECEITA, -4000.00", "RECEITA, 0.00", "DESPESA, 1500.00", "DESPESA, 0.00"})
    void recusaValorComSinalErradoOuZero(String tipo, String valor) {
        assertThatThrownBy(() -> recorrencia().tipo(tipo).valor(valor).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @CsvSource({"TRANSFERENCIA, -500.00", "SALDO_INICIAL, 100.00"})
    void recusaTipoQueNaoEReceitaNemDespesa(String tipo, String valor) {
        assertThatThrownBy(() -> recorrencia().tipo(tipo).valor(valor).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- frequência e mês do ano ----------

    @Test
    void aceitaMensalSemMesEAnualComMes() {
        recorrencia().frequencia("MENSAL", null).inserir();
        recorrencia().frequencia("ANUAL", 1).inserir();
        recorrencia().frequencia("ANUAL", 12).inserir();

        assertThat(contar("recorrencia")).isEqualTo(3);
    }

    @Test
    void recusaMensalComMesDoAno() {
        assertThatThrownBy(() -> recorrencia().frequencia("MENSAL", 3).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @CsvSource(
            value = {"NULL", "0", "13"},
            nullValues = "NULL")
    void recusaAnualSemMesValido(Integer mesDoAno) {
        assertThatThrownBy(() -> recorrencia().frequencia("ANUAL", mesDoAno).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaFrequenciaDesconhecida() {
        assertThatThrownBy(() -> recorrencia().frequencia("SEMANAL", null).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- regra da data ----------

    @ParameterizedTest
    @CsvSource(
            value = {"DIA_FIXO, 1", "DIA_FIXO, 31", "DIA_UTIL, 1", "DIA_UTIL, 15", "ULTIMO_DIA, NULL"},
            nullValues = "NULL")
    void aceitaRegraNosLimites(String regraTipo, Integer regraNumero) {
        recorrencia().regra(regraTipo, regraNumero).inserir();

        assertThat(contar("recorrencia")).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                "DIA_FIXO, 0",
                "DIA_FIXO, 32",
                "DIA_FIXO, NULL",
                "DIA_UTIL, 0",
                "DIA_UTIL, 16",
                "DIA_UTIL, NULL",
                "ULTIMO_DIA, 31",
                "QUINTO_DIA, 5"
            },
            nullValues = "NULL")
    void recusaRegraForaDosLimites(String regraTipo, Integer regraNumero) {
        assertThatThrownBy(() -> recorrencia().regra(regraTipo, regraNumero).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- início e fim ----------

    @Test
    void aceitaFimIgualAoInicioOuDepoisESemFim() {
        recorrencia().periodo(JANEIRO, JANEIRO).inserir();
        recorrencia().periodo(JANEIRO, LocalDate.of(2027, 12, 1)).inserir();
        recorrencia().periodo(JANEIRO, null).inserir();

        assertThat(contar("recorrencia")).isEqualTo(3);
    }

    @Test
    void recusaInicioForaDoDia1() {
        assertThatThrownBy(() ->
                        recorrencia().periodo(LocalDate.of(2027, 1, 15), null).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaFimForaDoDia1() {
        assertThatThrownBy(() -> recorrencia()
                        .periodo(JANEIRO, LocalDate.of(2027, 6, 30))
                        .inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaFimAntesDoInicio() {
        assertThatThrownBy(() -> recorrencia()
                        .periodo(JANEIRO, LocalDate.of(2026, 12, 1))
                        .inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- conta e categoria ----------

    @Test
    void aceitaCategoriaDoMesmoUsuarioEDoMesmoTipo() {
        UUID salario = criarCategoria(ana, "RECEITA", "Salário");

        recorrencia().categoria(salario).inserir();

        assertThat(contar("recorrencia")).isEqualTo(1);
    }

    @Test
    void recusaContaDeOutroUsuario() {
        UUID contaDaBia = criarConta(bia);

        assertThatThrownBy(() -> recorrencia().conta(contaDaBia).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaDeOutroUsuario() {
        UUID salarioDaBia = criarCategoria(bia, "RECEITA", "Salário");

        assertThatThrownBy(() -> recorrencia().categoria(salarioDaBia).inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaCategoriaDeTipoDiferente() {
        UUID mercado = criarCategoria(ana, "DESPESA", "Mercado");

        assertThatThrownBy(() -> recorrencia()
                        .tipo("RECEITA")
                        .valor("4000.00")
                        .categoria(mercado)
                        .inserir())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- ocorrências ----------

    @Test
    void recusaOMesmoMesDeReferenciaDuasVezes() {
        UUID salario = recorrencia().inserir();
        ocorrencia(ana, salario, JANEIRO, null, false, null);

        assertThatThrownBy(() -> ocorrencia(ana, salario, JANEIRO, null, true, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aceitaMesesDiferentesNaMesmaRecorrencia() {
        UUID salario = recorrencia().inserir();
        ocorrencia(ana, salario, JANEIRO, null, false, null);
        ocorrencia(ana, salario, LocalDate.of(2027, 2, 1), null, true, null);

        assertThat(contar("recorrencia_ocorrencia")).isEqualTo(2);
    }

    @Test
    void recusaMesDeReferenciaForaDoDia1() {
        UUID salario = recorrencia().inserir();

        assertThatThrownBy(() -> ocorrencia(ana, salario, LocalDate.of(2027, 1, 31), null, false, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaOcorrenciaPuladaEConfirmadaAoMesmoTempo() {
        UUID salario = recorrencia().inserir();
        UUID lancamento = lancar(ana, contaDaAna);

        assertThatThrownBy(() -> ocorrencia(ana, salario, JANEIRO, lancamento, true, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaOMesmoLancamentoEmDuasOcorrencias() {
        UUID salario = recorrencia().inserir();
        UUID lancamento = lancar(ana, contaDaAna);
        ocorrencia(ana, salario, JANEIRO, lancamento, false, null);

        assertThatThrownBy(() -> ocorrencia(ana, salario, LocalDate.of(2027, 2, 1), lancamento, false, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaOcorrenciaComRecorrenciaDeOutroUsuario() {
        UUID salarioDaBia = recorrencia().usuario(bia).conta(criarConta(bia)).inserir();

        assertThatThrownBy(() -> ocorrencia(ana, salarioDaBia, JANEIRO, null, false, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void recusaOcorrenciaComLancamentoDeOutroUsuario() {
        UUID salario = recorrencia().inserir();
        UUID lancamentoDaBia = lancar(bia, criarConta(bia));

        assertThatThrownBy(() -> ocorrencia(ana, salario, JANEIRO, lancamentoDaBia, false, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void excluirOLancamentoDeixaAOcorrenciaPendenteEMantemADataAjustada() {
        UUID aluguel = recorrencia().inserir();
        UUID lancamento = lancar(ana, contaDaAna);
        LocalDate dataAjustada = LocalDate.of(2027, 2, 2);
        UUID ocorrencia = ocorrencia(ana, aluguel, JANEIRO, lancamento, false, dataAjustada);

        jdbc.update("DELETE FROM lancamento WHERE id = ?", lancamento);

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT user_id, lancamento_id, pulada, data_ajustada FROM recorrencia_ocorrencia WHERE id = ?",
                ocorrencia);
        assertThat(linha.get("lancamento_id")).isNull();
        assertThat(linha.get("user_id")).isEqualTo(ana);
        assertThat(linha.get("pulada")).isEqualTo(false);
        assertThat(((Date) linha.get("data_ajustada")).toLocalDate()).isEqualTo(dataAjustada);
    }

    @Test
    void excluirARecorrenciaApagaAsOcorrenciasDela() {
        UUID salario = recorrencia().inserir();
        ocorrencia(ana, salario, JANEIRO, null, true, null);

        jdbc.update("DELETE FROM recorrencia WHERE id = ?", salario);

        assertThat(contar("recorrencia_ocorrencia")).isZero();
    }

    // ---------- exclusão do usuário ----------

    @Test
    void excluirUsuarioApagaAsRecorrenciasEAsOcorrenciasDele() {
        UUID salario = recorrencia()
                .categoria(criarCategoria(ana, "RECEITA", "Salário"))
                .inserir();
        ocorrencia(ana, salario, JANEIRO, lancar(ana, contaDaAna), false, null);
        ocorrencia(ana, salario, LocalDate.of(2027, 2, 1), null, true, null);
        UUID salarioDaBia = recorrencia().usuario(bia).conta(criarConta(bia)).inserir();
        ocorrencia(bia, salarioDaBia, JANEIRO, null, true, null);

        jdbc.update("DELETE FROM usuario WHERE id = ?", ana);

        assertThat(contarDoUsuario("recorrencia", ana)).isZero();
        assertThat(contarDoUsuario("recorrencia_ocorrencia", ana)).isZero();
        assertThat(contarDoUsuario("recorrencia", bia)).isEqualTo(1);
        assertThat(contarDoUsuario("recorrencia_ocorrencia", bia)).isEqualTo(1);
    }

    // ---------- auxiliares ----------

    private UUID criarUsuario(String email) {
        return jdbc.queryForObject(
                "INSERT INTO usuario (email, nome, hash_senha) VALUES (?, ?, '{noop}x') RETURNING id",
                UUID.class,
                email,
                email);
    }

    private UUID criarConta(UUID userId) {
        return jdbc.queryForObject("""
                INSERT INTO conta (user_id, nome, tipo, saldo_informado, data_referencia)
                VALUES (?, 'Conta', 'CORRENTE', 100.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId);
    }

    private UUID criarCategoria(UUID userId, String tipo, String nome) {
        return jdbc.queryForObject(
                "INSERT INTO categoria (user_id, tipo, nome) VALUES (?, ?, ?) RETURNING id",
                UUID.class,
                userId,
                tipo,
                nome);
    }

    private UUID lancar(UUID userId, UUID contaId) {
        return jdbc.queryForObject("""
                INSERT INTO lancamento (user_id, conta_id, tipo, valor, data)
                VALUES (?, ?, 'RECEITA', 4000.00, DATE '2026-12-14') RETURNING id
                """, UUID.class, userId, contaId);
    }

    private UUID ocorrencia(
            UUID userId,
            UUID recorrenciaId,
            LocalDate mesReferencia,
            UUID lancamentoId,
            boolean pulada,
            LocalDate dataAjustada) {
        return jdbc.queryForObject(
                """
                INSERT INTO recorrencia_ocorrencia
                    (user_id, recorrencia_id, mes_referencia, lancamento_id, pulada, data_ajustada)
                VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                """, UUID.class, userId, recorrenciaId, mesReferencia, lancamentoId, pulada, dataAjustada);
    }

    private NovaRecorrencia recorrencia() {
        return new NovaRecorrencia();
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class);
    }

    private int contarDoUsuario(String tabela, UUID userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE user_id = ?", Integer.class, userId);
    }

    /** Uma recorrência válida da Ana (salário mensal no 5º dia útil), mudando só o campo de cada teste. */
    private final class NovaRecorrencia {
        private UUID userId = ana;
        private UUID contaId = contaDaAna;
        private UUID categoriaId;
        private String tipo = "RECEITA";
        private String valor = "4000.00";
        private String frequencia = "MENSAL";
        private Integer mesDoAno;
        private String regraTipo = "DIA_UTIL";
        private Integer regraNumero = 5;
        private LocalDate inicio = JANEIRO;
        private LocalDate fim;

        NovaRecorrencia usuario(UUID userId) {
            this.userId = userId;
            return this;
        }

        NovaRecorrencia conta(UUID contaId) {
            this.contaId = contaId;
            return this;
        }

        NovaRecorrencia categoria(UUID categoriaId) {
            this.categoriaId = categoriaId;
            return this;
        }

        NovaRecorrencia tipo(String tipo) {
            this.tipo = tipo;
            return this;
        }

        NovaRecorrencia valor(String valor) {
            this.valor = valor;
            return this;
        }

        NovaRecorrencia frequencia(String frequencia, Integer mesDoAno) {
            this.frequencia = frequencia;
            this.mesDoAno = mesDoAno;
            return this;
        }

        NovaRecorrencia regra(String regraTipo, Integer regraNumero) {
            this.regraTipo = regraTipo;
            this.regraNumero = regraNumero;
            return this;
        }

        NovaRecorrencia periodo(LocalDate inicio, LocalDate fim) {
            this.inicio = inicio;
            this.fim = fim;
            return this;
        }

        UUID inserir() {
            return jdbc.queryForObject(
                    """
                    INSERT INTO recorrencia (user_id, conta_id, categoria_id, nome, tipo, valor, frequencia,
                                             mes_do_ano, regra_tipo, regra_numero, inicio, fim)
                    VALUES (?, ?, ?, 'Salário', ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                    """,
                    UUID.class,
                    userId,
                    contaId,
                    categoriaId,
                    tipo,
                    new BigDecimal(valor),
                    frequencia,
                    mesDoAno,
                    regraTipo,
                    regraNumero,
                    inicio,
                    fim);
        }
    }
}
