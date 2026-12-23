package br.com.contai.infra.cartao.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Constraints da V6 (cartões, compras e faturas) contra o Postgres do Testcontainers (ADR 0027). Usa SQL direto
 * porque ainda não existem entidades de cartão: o que se testa aqui é o banco, não o domínio.
 *
 * <p>Cada recusa confere o nome da constraint: só a exceção não diria se o banco recusou pelo motivo certo.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MigrationCartoesTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    private static final LocalDate DEZEMBRO = LocalDate.of(2026, 12, 1);
    private static final LocalDate JANEIRO = LocalDate.of(2027, 1, 1);
    private static final LocalDate DIA_10 = LocalDate.of(2027, 1, 10);
    private static final LocalDate FEVEREIRO = LocalDate.of(2027, 2, 1);

    @Autowired
    JdbcTemplate jdbc;

    private UUID ana;
    private UUID bia;
    private UUID contaDaAna;
    private UUID contaDaBia;
    private UUID cartaoDaAna;
    private UUID cartaoDaBia;

    @BeforeEach
    void criarUsuariosContasECartoes() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
        contaDaAna = conta(ana);
        contaDaBia = conta(bia);
        cartaoDaAna = cartao();
        cartaoDaBia = cartao("user_id", bia, "conta_id", contaDaBia);
    }

    // ---------- cartão ----------

    @ParameterizedTest
    @CsvSource(
            value = {
                "DIA_FIXO, 1, DIA_FIXO, 31",
                "DIA_FIXO, 28, DIA_FIXO, 5",
                "ULTIMO_DIA, NULL, DIA_FIXO, 10",
                "DIA_FIXO, 25, ULTIMO_DIA, NULL",
                "DIA_UTIL, 1, DIA_UTIL, 15"
            },
            nullValues = "NULL")
    void aceitaRegrasDoMesmoJeitoDeContar(String fechaTipo, Integer fecha, String venceTipo, Integer vence) {
        cartaoComRegras(fechaTipo, fecha, venceTipo, vence);

        assertThat(contarDoUsuario("cartao", ana)).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                "DIA_UTIL, 5, DIA_FIXO, 10",
                "DIA_FIXO, 5, DIA_UTIL, 10",
                "DIA_UTIL, 5, ULTIMO_DIA, NULL",
                "ULTIMO_DIA, NULL, DIA_UTIL, 10"
            },
            nullValues = "NULL")
    void recusaMisturarDiaUtilComDiaDoMes(String fechaTipo, Integer fecha, String venceTipo, Integer vence) {
        recusa("cartao_mesmo_jeito_de_contar_check", () -> cartaoComRegras(fechaTipo, fecha, venceTipo, vence));
    }

    // "outro" é uma regra válida que conta do mesmo jeito, para só a constraint testada recusar
    @ParameterizedTest
    @CsvSource(
            value = {
                "DIA_FIXO, 0, DIA_FIXO",
                "DIA_FIXO, 32, DIA_FIXO",
                "DIA_FIXO, NULL, DIA_FIXO",
                "ULTIMO_DIA, 31, DIA_FIXO",
                "QUINTO_DIA, 5, DIA_FIXO",
                "DIA_UTIL, 0, DIA_UTIL",
                "DIA_UTIL, 16, DIA_UTIL",
                "DIA_UTIL, NULL, DIA_UTIL"
            },
            nullValues = "NULL")
    void recusaRegraForaDosLimites(String tipo, Integer numero, String outro) {
        // O savepoint é necessário porque, no Postgres, o primeiro erro aborta a transação do teste
        jdbc.execute("SAVEPOINT antes");
        recusa("cartao_fechamento_check", () -> cartaoComRegras(tipo, numero, outro, 10));
        jdbc.execute("ROLLBACK TO SAVEPOINT antes");
        recusa("cartao_vencimento_check", () -> cartaoComRegras(outro, 10, tipo, numero));
    }

    @Test
    void aceitaLimiteVazioOuMaiorQueZero() {
        cartao("limite", null);
        cartao("limite", new BigDecimal("0.01"));

        assertThat(contarDoUsuario("cartao", ana)).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-100.00"})
    void recusaLimiteZeroOuNegativo(String limite) {
        recusa("cartao_limite_check", () -> cartao("limite", new BigDecimal(limite)));
    }

    @Test
    void recusaPrimeiraFaturaDoCartaoForaDoDia1() {
        recusa("cartao_primeira_fatura_check", () -> cartao("primeira_fatura", DIA_10));
    }

    @Test
    void recusaCartaoComContaDeOutroUsuario() {
        recusa("cartao_conta_fk", () -> cartao("conta_id", contaDaBia));
    }

    // ---------- compra ----------

    @Test
    void aceitaCompraNegativaEEstornoPositivo() {
        compra();
        compra("tipo", "ESTORNO", "valor", new BigDecimal("50.00"));

        assertThat(contarDoUsuario("compra", ana)).isEqualTo(2);
    }

    @Test
    void compraNasceSemFaturaEscolhida() {
        Map<String, Object> linha = buscar("compra", compra());

        assertThat(linha.get("fatura_escolhida")).isEqualTo(false);
    }

    @ParameterizedTest
    @CsvSource({"COMPRA, 300.00", "COMPRA, 0.00", "ESTORNO, -50.00", "ESTORNO, 0.00"})
    void recusaCompraComSinalErradoOuZero(String tipo, String valor) {
        recusa("compra_sinal_check", () -> compra("tipo", tipo, "valor", new BigDecimal(valor)));
    }

    @Test
    void recusaTipoDeCompraDesconhecido() {
        // O CHECK de sinal também recusa, e o Postgres confere os CHECKs em ordem alfabética
        recusa("compra_sinal_check", () -> compra("tipo", "DESPESA"));
    }

    @Test
    void aceitaDe1A48Parcelas() {
        compra("parcelas", 1);
        compra("parcelas", 48, "ultima_fatura", LocalDate.of(2030, 12, 1));

        assertThat(contarDoUsuario("compra", ana)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 49})
    void recusaParcelasForaDosLimites(int parcelas) {
        recusa("compra_parcelas_check", () -> compra("parcelas", parcelas));
    }

    @Test
    void parcelasAnterioresSomadasVaoAte48() {
        compra("parcelas", 1, "parcelas_anteriores", 47);

        recusa("compra_parcelas_somadas_check", () -> compra("parcelas", 2, "parcelas_anteriores", 47));
    }

    @Test
    void recusaParcelasAnterioresNegativas() {
        recusa("compra_parcelas_somadas_check", () -> compra("parcelas_anteriores", -1));
    }

    @Test
    void recusaEstornoComParcelasAnteriores() {
        BigDecimal valor = new BigDecimal("50.00");
        recusa(
                "compra_estorno_sem_anteriores_check",
                () -> compra("tipo", "ESTORNO", "valor", valor, "parcelas_anteriores", 1));
    }

    @Test
    void recusaEstornoParcelado() {
        BigDecimal valor = new BigDecimal("50.00");

        recusa("compra_estorno_check", () -> compra("tipo", "ESTORNO", "valor", valor, "parcelas", 2));
    }

    @Test
    void recusaPrimeiraFaturaDaCompraForaDoDia1() {
        Object[] mudancas = {"primeira_fatura", DIA_10, "ultima_fatura", FEVEREIRO};

        recusa("compra_primeira_fatura_check", () -> compra(mudancas));
    }

    @Test
    void recusaUltimaFaturaForaDoDia1() {
        recusa("compra_ultima_fatura_check", () -> compra("ultima_fatura", DIA_10));
    }

    @Test
    void recusaUltimaFaturaAntesDaPrimeira() {
        recusa("compra_ultima_fatura_check", () -> compra("ultima_fatura", DEZEMBRO));
    }

    @Test
    void recusaCompraEmCartaoDeOutroUsuario() {
        recusa("compra_cartao_fk", () -> compra("cartao_id", cartaoDaBia));
    }

    @Test
    void aceitaCategoriaDeDespesaNaCompraENoEstorno() {
        UUID mercado = categoria(ana, "DESPESA");
        compra("categoria_id", mercado);
        compra("categoria_id", mercado, "tipo", "ESTORNO", "valor", new BigDecimal("50.00"));

        assertThat(contarDoUsuario("compra", ana)).isEqualTo(2);
    }

    @Test
    void recusaCompraComCategoriaDeOutroUsuario() {
        UUID mercadoDaBia = categoria(bia, "DESPESA");

        recusa("compra_categoria_fk", () -> compra("categoria_id", mercadoDaBia));
    }

    @Test
    void recusaCompraComCategoriaDeReceita() {
        UUID salario = categoria(ana, "RECEITA");

        recusa("compra_categoria_fk", () -> compra("categoria_id", salario));
    }

    @Test
    void recusaTrocarOTipoDaCategoriaParaAceitarReceita() {
        recusa("compra_tipo_categoria_check", () -> compra("tipo_categoria", "RECEITA"));
    }

    @Test
    void recusaExcluirCartaoComCompra() {
        compra();

        recusa("compra_cartao_fk", () -> excluir("cartao", cartaoDaAna));
    }

    // ---------- fatura ----------

    @Test
    void recusaAMesmaFaturaDuasVezes() {
        fatura();

        recusa("fatura_mes_key", () -> fatura());
    }

    @Test
    void aceitaOMesmoMesEmCartoesDiferentes() {
        fatura();
        fatura("cartao_id", cartao());

        assertThat(contarDoUsuario("fatura", ana)).isEqualTo(2);
    }

    @Test
    void recusaMesDeReferenciaForaDoDia1() {
        recusa("fatura_mes_check", () -> fatura("mes_referencia", DIA_10));
    }

    @Test
    void recusaFaturaDeCartaoDeOutroUsuario() {
        recusa("fatura_cartao_fk", () -> fatura("cartao_id", cartaoDaBia));
    }

    @Test
    void recusaFaturaComLancamentoDeOutroUsuario() {
        UUID pagamentoDaBia = pagamento("user_id", bia, "conta_id", contaDaBia);

        recusa("fatura_lancamento_fk", () -> fatura("lancamento_id", pagamentoDaBia));
    }

    @Test
    void recusaOMesmoPagamentoEmDuasFaturas() {
        UUID pagamento = pagamento();
        fatura("lancamento_id", pagamento);

        recusa("fatura_lancamento_key", () -> fatura("mes_referencia", FEVEREIRO, "lancamento_id", pagamento));
    }

    @Test
    void excluirOPagamentoReabreAFaturaEMantemAsDatasAjustadas() {
        UUID pagamento = pagamento();
        LocalDate dia6 = LocalDate.of(2027, 1, 6);
        UUID fatura = fatura("lancamento_id", pagamento, "fechamento_ajustado", dia6, "vencimento_ajustado", DIA_10);

        excluir("lancamento", pagamento);

        Map<String, Object> linha = buscar("fatura", fatura);
        assertThat(linha.get("lancamento_id")).isNull();
        assertThat(linha.get("user_id")).isEqualTo(ana);
        assertThat(linha.get("fechamento_ajustado")).isEqualTo(Date.valueOf(dia6));
        assertThat(linha.get("vencimento_ajustado")).isEqualTo(Date.valueOf(DIA_10));
    }

    @Test
    void excluirOCartaoApagaAsFaturasDele() {
        fatura();

        excluir("cartao", cartaoDaAna);

        assertThat(contarDoUsuario("fatura", ana)).isZero();
    }

    // ---------- lançamento ----------

    @Test
    void aceitaPagamentoDeFaturaNegativo() {
        pagamento();

        assertThat(contarDoUsuario("lancamento", ana)).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"PAGAMENTO_FATURA, 950.00", "PAGAMENTO_FATURA, 0.00", "RECEITA, -10.00", "DESPESA, 10.00"})
    void recusaLancamentoComSinalErradoOuZero(String tipo, String valor) {
        recusa("lancamento_sinal_check", () -> pagamento("tipo", tipo, "valor", new BigDecimal(valor)));
    }

    @Test
    void recusaPagamentoDeFaturaComCategoria() {
        UUID mercado = categoria(ana, "DESPESA");

        recusa("lancamento_categoria_fk", () -> pagamento("categoria_id", mercado));
    }

    // ---------- recorrência no cartão ----------

    @Test
    void aceitaRecorrenciaEmContaOuEmCartao() {
        recorrenciaNaConta();
        recorrenciaNoCartao();

        assertThat(contarDoUsuario("recorrencia", ana)).isEqualTo(2);
    }

    @Test
    void recusaRecorrenciaEmContaECartaoAoMesmoTempo() {
        recusa("recorrencia_conta_ou_cartao_check", () -> recorrenciaNaConta("cartao_id", cartaoDaAna));
    }

    @Test
    void recusaRecorrenciaSemContaESemCartao() {
        recusa("recorrencia_conta_ou_cartao_check", () -> recorrenciaNaConta("conta_id", null));
    }

    @Test
    void recusaReceitaNoCartao() {
        BigDecimal valor = new BigDecimal("40.00");

        recusa("recorrencia_cartao_despesa_check", () -> recorrenciaNoCartao("tipo", "RECEITA", "valor", valor));
    }

    @Test
    void recusaRecorrenciaEmCartaoDeOutroUsuario() {
        recusa("recorrencia_cartao_fk", () -> recorrenciaNoCartao("cartao_id", cartaoDaBia));
    }

    // ---------- ocorrência confirmada com compra ----------

    @ParameterizedTest
    @CsvSource({"true, true, false", "true, false, true", "false, true, true", "true, true, true"})
    void recusaOcorrenciaEmMaisDeUmaSituacao(boolean pulada, boolean comLancamento, boolean comCompra) {
        UUID netflix = recorrenciaNoCartao();
        UUID lancamento = comLancamento ? pagamento() : null;
        UUID compra = comCompra ? compra() : null;
        Object[] situacao = {"pulada", pulada, "lancamento_id", lancamento, "compra_id", compra};

        recusa("recorrencia_ocorrencia_situacao_check", () -> ocorrencia(netflix, JANEIRO, situacao));
    }

    @Test
    void recusaAMesmaCompraEmDuasOcorrencias() {
        UUID netflix = recorrenciaNoCartao();
        UUID compra = compra();
        ocorrencia(netflix, JANEIRO, "compra_id", compra);

        recusa("recorrencia_ocorrencia_compra_key", () -> ocorrencia(netflix, FEVEREIRO, "compra_id", compra));
    }

    @Test
    void recusaOcorrenciaComCompraDeOutroUsuario() {
        UUID netflix = recorrenciaNoCartao();
        UUID daBia = compra("user_id", bia, "cartao_id", cartaoDaBia);

        recusa("recorrencia_ocorrencia_compra_fk", () -> ocorrencia(netflix, JANEIRO, "compra_id", daBia));
    }

    @Test
    void excluirACompraDeixaAOcorrenciaPendente() {
        UUID compra = compra();
        UUID ocorrencia = ocorrencia(recorrenciaNoCartao(), JANEIRO, "compra_id", compra);

        excluir("compra", compra);

        Map<String, Object> linha = buscar("recorrencia_ocorrencia", ocorrencia);
        assertThat(linha.get("compra_id")).isNull();
        assertThat(linha.get("lancamento_id")).isNull();
        assertThat(linha.get("pulada")).isEqualTo(false);
        assertThat(linha.get("user_id")).isEqualTo(ana);
    }

    // ---------- exclusão do usuário ----------

    @Test
    void excluirUsuarioApagaTudoDeleESoDele() {
        UUID compra = compra("categoria_id", categoria(ana, "DESPESA"));
        fatura("lancamento_id", pagamento());
        ocorrencia(recorrenciaNoCartao(), JANEIRO, "compra_id", compra);
        compra("user_id", bia, "cartao_id", cartaoDaBia);
        fatura("user_id", bia, "cartao_id", cartaoDaBia);

        excluir("usuario", ana);

        for (String tabela : List.of("cartao", "compra", "fatura", "recorrencia", "recorrencia_ocorrencia")) {
            assertThat(contarDoUsuario(tabela, ana)).as(tabela).isZero();
        }
        for (String tabela : List.of("cartao", "compra", "fatura")) {
            assertThat(contarDoUsuario(tabela, bia)).as(tabela).isEqualTo(1);
        }
    }

    // ---------- auxiliares ----------
    // "mudancas" são nomes de coluna e valores alternados: cada teste muda só o que importa em uma linha válida.

    private static void recusa(String constraint, ThrowingCallable comando) {
        assertThatThrownBy(comando)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("\"" + constraint + "\"");
    }

    private UUID usuario(String email) {
        return inserir("usuario", linha("email", email, "nome", email, "hash_senha", "{noop}x"));
    }

    private UUID conta(UUID userId) {
        Map<String, Object> linha = linha("user_id", userId, "nome", "Conta", "tipo", "CORRENTE");
        linha.put("saldo_informado", new BigDecimal("100.00"));
        linha.put("data_referencia", HOJE);
        return inserir("conta", linha);
    }

    private UUID categoria(UUID userId, String tipo) {
        return inserir("categoria", linha("user_id", userId, "tipo", tipo, "nome", "Categoria"));
    }

    /** Fecha no dia 5 e vence no dia 10. */
    private UUID cartao(Object... mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "nome", "Nubank", "conta_id", contaDaAna);
        linha.put("fechamento_tipo", "DIA_FIXO");
        linha.put("fechamento_numero", 5);
        linha.put("vencimento_tipo", "DIA_FIXO");
        linha.put("vencimento_numero", 10);
        linha.put("primeira_fatura", JANEIRO);
        linha.putAll(linha(mudancas));
        return inserir("cartao", linha);
    }

    private UUID cartaoComRegras(String fechaTipo, Integer fecha, String venceTipo, Integer vence) {
        Map<String, Object> regras = linha("fechamento_tipo", fechaTipo, "fechamento_numero", fecha);
        regras.put("vencimento_tipo", venceTipo);
        regras.put("vencimento_numero", vence);
        Map<String, Object> linha = linha("user_id", ana, "nome", "Nubank", "conta_id", contaDaAna);
        linha.put("primeira_fatura", JANEIRO);
        linha.putAll(regras);
        return inserir("cartao", linha);
    }

    /** À vista, na fatura de janeiro. */
    private UUID compra(Object... mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "cartao_id", cartaoDaAna, "tipo", "COMPRA");
        linha.put("valor", new BigDecimal("-300.00"));
        linha.put("parcelas", 1);
        linha.put("data", HOJE);
        linha.put("primeira_fatura", JANEIRO);
        linha.put("ultima_fatura", JANEIRO);
        linha.putAll(linha(mudancas));
        return inserir("compra", linha);
    }

    /** A de janeiro, sem ajuste e sem pagamento. */
    private UUID fatura(Object... mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "cartao_id", cartaoDaAna, "mes_referencia", JANEIRO);
        linha.putAll(linha(mudancas));
        return inserir("fatura", linha);
    }

    private UUID pagamento(Object... mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "conta_id", contaDaAna, "tipo", "PAGAMENTO_FATURA");
        linha.put("valor", new BigDecimal("-950.00"));
        linha.put("data", HOJE);
        linha.putAll(linha(mudancas));
        return inserir("lancamento", linha);
    }

    private UUID recorrenciaNoCartao(Object... mudancas) {
        Map<String, Object> linha = linha("conta_id", null, "cartao_id", cartaoDaAna);
        linha.putAll(linha(mudancas));
        return recorrencia(linha);
    }

    private UUID recorrenciaNaConta(Object... mudancas) {
        Map<String, Object> linha = linha("conta_id", contaDaAna);
        linha.putAll(linha(mudancas));
        return recorrencia(linha);
    }

    private UUID recorrencia(Map<String, Object> mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "nome", "Netflix", "tipo", "DESPESA");
        linha.put("valor", new BigDecimal("-40.00"));
        linha.put("frequencia", "MENSAL");
        linha.put("regra_tipo", "DIA_FIXO");
        linha.put("regra_numero", 15);
        linha.put("inicio", JANEIRO);
        linha.putAll(mudancas);
        return inserir("recorrencia", linha);
    }

    private UUID ocorrencia(UUID recorrenciaId, LocalDate mes, Object... mudancas) {
        Map<String, Object> linha = linha("user_id", ana, "recorrencia_id", recorrenciaId, "mes_referencia", mes);
        linha.putAll(linha(mudancas));
        return inserir("recorrencia_ocorrencia", linha);
    }

    private static Map<String, Object> linha(Object... nomesEValores) {
        Map<String, Object> linha = new LinkedHashMap<>();
        for (int i = 0; i < nomesEValores.length; i += 2) {
            linha.put((String) nomesEValores[i], nomesEValores[i + 1]);
        }
        return linha;
    }

    private UUID inserir(String tabela, Map<String, Object> linha) {
        String colunas = String.join(", ", linha.keySet());
        String parametros = String.join(", ", Collections.nCopies(linha.size(), "?"));
        String sql = "INSERT INTO " + tabela + " (" + colunas + ") VALUES (" + parametros + ") RETURNING id";
        return jdbc.queryForObject(sql, UUID.class, linha.values().toArray());
    }

    private Map<String, Object> buscar(String tabela, UUID id) {
        return jdbc.queryForMap("SELECT * FROM " + tabela + " WHERE id = ?", id);
    }

    private void excluir(String tabela, UUID id) {
        jdbc.update("DELETE FROM " + tabela + " WHERE id = ?", id);
    }

    private int contarDoUsuario(String tabela, UUID userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE user_id = ?", Integer.class, userId);
    }
}
