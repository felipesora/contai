package br.com.contai.domain.recorrencia.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RecorrenciaTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);
    private final UUID ana = UUID.randomUUID();
    private final Conta nubank = conta("Nubank", false);
    private final Categoria salario = categoria("Salário", TipoCategoria.RECEITA, false);

    // ---------- criar ----------

    @Test
    void criaSalarioMensalNoQuintoDiaUtil() {
        Recorrencia r = salario().criar();

        assertThat(r.getId()).isNotNull();
        assertThat(r.getUserId()).isEqualTo(ana);
        assertThat(r.getNome()).isEqualTo("Salário");
        assertThat(r.getTipo()).isEqualTo(TipoMovimento.RECEITA);
        assertThat(r.getValor()).isEqualByComparingTo("4000.00");
        assertThat(r.getContaId()).isEqualTo(nubank.getId());
        assertThat(r.getCategoriaId()).isEqualTo(salario.getId());
        assertThat(r.getFrequencia()).isEqualTo(Frequencia.MENSAL);
        assertThat(r.getMesDoAno()).isNull();
        assertThat(r.getRegra()).isEqualTo(RegraDeData.diaUtil(5));
        assertThat(r.getInicio()).isEqualTo(JANEIRO);
        assertThat(r.getFim()).isNull();
        assertThat(r.getCriadoEm()).isEqualTo(Instant.now(clock));
    }

    @Test
    void criaIpvaAnualEmMarcoSemCategoria() {
        Recorrencia r = salario()
                .nome("IPVA")
                .tipo(TipoMovimento.DESPESA)
                .valor("-1800.00")
                .categoria(null)
                .frequencia(Frequencia.ANUAL, 3)
                .regra(RegraDeData.diaFixo(20))
                .criar();

        assertThat(r.getFrequencia()).isEqualTo(Frequencia.ANUAL);
        assertThat(r.getMesDoAno()).isEqualTo(3);
        assertThat(r.getValor()).isEqualByComparingTo("-1800.00");
        assertThat(r.getCategoriaId()).isNull();
    }

    @Test
    void nomeSemEspacosNasPontas() {
        assertThat(salario().nome("  Salário  ").criar().getNome()).isEqualTo("Salário");
    }

    @Test
    void aceitaNomeComCemCaracteresERepetido() {
        String cem = "a".repeat(100);

        assertThat(salario().nome(cem).criar().getNome()).isEqualTo(cem);
        assertThat(salario().nome(cem).criar().getNome()).isEqualTo(cem);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void recusaNomeVazio(String nome) {
        assertThatThrownBy(() -> salario().nome(nome).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe o nome da recorrência.");
    }

    @Test
    void recusaNomeNulo() {
        assertThatThrownBy(() -> salario().nome(null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaNomeComMaisDeCemCaracteres() {
        assertThatThrownBy(() -> salario().nome("a".repeat(101)).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaSemTipo() {
        assertThatThrownBy(() -> salario().tipo(null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @ParameterizedTest
    @CsvSource({"RECEITA, -4000.00", "RECEITA, 0.00", "DESPESA, 1500.00", "DESPESA, 0.00"})
    void recusaValorComSinalErradoOuZero(TipoMovimento tipo, String valor) {
        assertThatThrownBy(
                        () -> salario().tipo(tipo).categoria(null).valor(valor).criar())
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaValorComMaisDeDuasCasas() {
        assertThatThrownBy(() -> salario().valor("4000.001").criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaSemConta() {
        assertThatThrownBy(() -> salario().conta(null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaContaArquivada() {
        assertThatThrownBy(() -> salario().conta(conta("Antiga", true)).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A conta Antiga está arquivada. Desarquive-a para usar de novo.");
    }

    @Test
    void recusaCategoriaDeOutroTipo() {
        Categoria mercado = categoria("Mercado", TipoCategoria.DESPESA, false);

        assertThatThrownBy(() -> salario().categoria(mercado).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Mercado é de despesa, e esta recorrência é uma receita.");
    }

    @Test
    void recusaCategoriaArquivada() {
        assertThatThrownBy(() -> salario()
                        .categoria(categoria("Bônus", TipoCategoria.RECEITA, true))
                        .criar())
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaSemFrequencia() {
        assertThatThrownBy(() -> salario().frequencia(null, null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaMensalComMesDoAno() {
        assertThatThrownBy(() -> salario().frequencia(Frequencia.MENSAL, 3).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A recorrência mensal não tem mês do ano.");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 13})
    void recusaAnualComMesForaDe1a12(int mes) {
        assertThatThrownBy(() -> salario().frequencia(Frequencia.ANUAL, mes).criar())
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaAnualSemMesDoAno() {
        assertThatThrownBy(() -> salario().frequencia(Frequencia.ANUAL, null).criar())
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 12})
    void aceitaAnualNosLimitesDoMes(int mes) {
        assertThat(salario().frequencia(Frequencia.ANUAL, mes).criar().getMesDoAno())
                .isEqualTo(mes);
    }

    @Test
    void recusaSemRegra() {
        assertThatThrownBy(() -> salario().regra(null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void aceitaInicioNoMesAtual() {
        assertThat(salario().periodo(DEZEMBRO, null).criar().getInicio()).isEqualTo(DEZEMBRO);
    }

    @Test
    void recusaInicioNoMesPassado() {
        assertThatThrownBy(() -> salario().periodo(YearMonth.of(2026, 11), null).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O início deve ser o mês atual ou um mês futuro.");
    }

    @Test
    void recusaSemInicio() {
        assertThatThrownBy(() -> salario().periodo(null, null).criar()).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void aceitaFimIgualAoInicio() {
        assertThat(salario().periodo(JANEIRO, JANEIRO).criar().getFim()).isEqualTo(JANEIRO);
    }

    @Test
    void recusaFimAntesDoInicio() {
        assertThatThrownBy(() -> salario().periodo(JANEIRO, DEZEMBRO).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O fim não pode ser antes do início.");
    }

    // ---------- encerrada ----------

    @Test
    void semFimNuncaEstaEncerrada() {
        assertThat(salario().criar().isEncerrada(YearMonth.of(2099, 1))).isFalse();
    }

    @Test
    void noMesDoFimAindaNaoEstaEncerrada() {
        Recorrencia r = salario().periodo(JANEIRO, YearMonth.of(2027, 6)).criar();

        assertThat(r.isEncerrada(YearMonth.of(2027, 6))).isFalse();
        assertThat(r.isEncerrada(YearMonth.of(2027, 7))).isTrue();
    }

    // ---------- mês de referência ----------

    @Test
    void mensalTemTodoMesEntreOInicioEOFim() {
        Recorrencia r = salario().periodo(JANEIRO, YearMonth.of(2027, 6)).criar();

        assertThat(r.temMesDeReferencia(DEZEMBRO)).isFalse();
        assertThat(r.temMesDeReferencia(JANEIRO)).isTrue();
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 6))).isTrue();
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 7))).isFalse();
    }

    @Test
    void anualSoTemOMesDela() {
        Recorrencia r = salario().frequencia(Frequencia.ANUAL, 3).criar();

        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 2))).isFalse();
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 3))).isTrue();
        assertThat(r.temMesDeReferencia(YearMonth.of(2030, 3))).isTrue();
    }

    @Test
    void dataPelaRegraUsaOTipoParaAjustarODia() {
        // 31/01/2027 é domingo: receita antecipa para o dia de banco anterior, sexta 29/01; despesa passa para
        // segunda, 01/02
        Recorrencia receita = salario().regra(RegraDeData.diaFixo(31)).criar();
        Recorrencia despesa = salario()
                .tipo(TipoMovimento.DESPESA)
                .valor("-1500.00")
                .categoria(null)
                .regra(RegraDeData.diaFixo(31))
                .criar();

        assertThat(receita.dataPelaRegra(JANEIRO)).isEqualTo(LocalDate.of(2027, 1, 29));
        assertThat(despesa.dataPelaRegra(JANEIRO)).isEqualTo(LocalDate.of(2027, 2, 1));
    }

    // ---------- editar ----------

    @Test
    void editaNomeValorContaCategoriaERegra() {
        Recorrencia r = salario().criar();
        Conta inter = conta("Inter", false);
        Categoria extra = categoria("Renda extra", TipoCategoria.RECEITA, false);

        r.editar("Salário novo", new BigDecimal("4500.00"), inter, null, extra, RegraDeData.ultimoDia(), DEZEMBRO);

        assertThat(r.getNome()).isEqualTo("Salário novo");
        assertThat(r.getValor()).isEqualByComparingTo("4500.00");
        assertThat(r.getContaId()).isEqualTo(inter.getId());
        assertThat(r.getCategoriaId()).isEqualTo(extra.getId());
        assertThat(r.getRegra()).isEqualTo(RegraDeData.ultimoDia());
    }

    @Test
    void editarNaoMudaOsCamposFixos() {
        Recorrencia r =
                salario().frequencia(Frequencia.ANUAL, 3).periodo(JANEIRO, null).criar();

        r.editar("Outro", new BigDecimal("10.00"), nubank, null, null, RegraDeData.diaFixo(1), DEZEMBRO);

        assertThat(r.getTipo()).isEqualTo(TipoMovimento.RECEITA);
        assertThat(r.getFrequencia()).isEqualTo(Frequencia.ANUAL);
        assertThat(r.getMesDoAno()).isEqualTo(3);
        assertThat(r.getInicio()).isEqualTo(JANEIRO);
        assertThat(r.getFim()).isNull();
    }

    @Test
    void editarComCategoriaNulaTiraACategoria() {
        Recorrencia r = salario().criar();

        r.editar("Salário", new BigDecimal("4000.00"), nubank, null, null, RegraDeData.diaUtil(5), DEZEMBRO);

        assertThat(r.getCategoriaId()).isNull();
    }

    @Test
    void editarMantendoContaECategoriaArquivadasFunciona() {
        Recorrencia r = salario().criar();
        Conta nubankArquivada = arquivada(nubank);
        Categoria salarioArquivada = arquivada(salario);

        r.editar(
                "Salário",
                new BigDecimal("4100.00"),
                nubankArquivada,
                null,
                salarioArquivada,
                RegraDeData.diaUtil(5),
                DEZEMBRO);

        assertThat(r.getContaId()).isEqualTo(nubank.getId());
        assertThat(r.getCategoriaId()).isEqualTo(salario.getId());
        assertThat(r.getValor()).isEqualByComparingTo("4100.00");
    }

    @Test
    void editarParaOutraContaArquivadaERecusado() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.editar(
                        "Salário",
                        new BigDecimal("4000.00"),
                        conta("Antiga", true),
                        null,
                        salario,
                        RegraDeData.diaUtil(5),
                        DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(r.getContaId()).isEqualTo(nubank.getId());
    }

    @Test
    void editarParaOutraCategoriaArquivadaERecusado() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.editar(
                        "Salário",
                        new BigDecimal("4000.00"),
                        nubank,
                        null,
                        categoria("Bônus", TipoCategoria.RECEITA, true),
                        RegraDeData.diaUtil(5),
                        DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(r.getCategoriaId()).isEqualTo(salario.getId());
    }

    @Test
    void editarComValorDeSinalErradoNaoMudaNada() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.editar(
                        "Outro nome",
                        new BigDecimal("-10.00"),
                        nubank,
                        null,
                        salario,
                        RegraDeData.diaUtil(5),
                        DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(r.getNome()).isEqualTo("Salário");
        assertThat(r.getValor()).isEqualByComparingTo("4000.00");
    }

    @Test
    void editarEncerradaERecusadoENaoMudaNada() {
        Recorrencia r = salario().periodo(DEZEMBRO, DEZEMBRO).criar();

        assertThatThrownBy(() -> r.editar(
                        "Outro nome", new BigDecimal("10.00"), nubank, null, salario, RegraDeData.diaUtil(5), JANEIRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A recorrência está encerrada e não pode ser editada.");
        assertThat(r.getNome()).isEqualTo("Salário");
    }

    // ---------- encerrar ----------

    @Test
    void encerrarGravaOUltimoMes() {
        Recorrencia r = salario().criar();

        r.encerrar(YearMonth.of(2027, 3), null, DEZEMBRO);

        assertThat(r.getFim()).isEqualTo(YearMonth.of(2027, 3));
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 3))).isTrue();
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 4))).isFalse();
    }

    @Test
    void encerrarNumMesPassadoDescartaOsAtrasados() {
        Recorrencia r = salario().criar();

        r.encerrar(JANEIRO, null, YearMonth.of(2027, 5));

        assertThat(r.isEncerrada(YearMonth.of(2027, 5))).isTrue();
        assertThat(r.temMesDeReferencia(YearMonth.of(2027, 2))).isFalse();
    }

    @Test
    void encerrarNoUltimoConfirmadoEPermitido() {
        Recorrencia r = salario().criar();

        r.encerrar(YearMonth.of(2027, 2), YearMonth.of(2027, 2), DEZEMBRO);

        assertThat(r.getFim()).isEqualTo(YearMonth.of(2027, 2));
    }

    @Test
    void encerrarAntesDoInicioERecusado() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.encerrar(DEZEMBRO, null, DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O último mês não pode ser antes do início, 01/2027.");
        assertThat(r.getFim()).isNull();
    }

    @Test
    void encerrarAntesDoUltimoConfirmadoERecusado() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.encerrar(JANEIRO, YearMonth.of(2027, 2), DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O último mês não pode ser antes de 02/2027, que já foi confirmado.");
        assertThat(r.getFim()).isNull();
    }

    @Test
    void encerrarJaEncerradaERecusado() {
        Recorrencia r = salario().periodo(DEZEMBRO, DEZEMBRO).criar();

        assertThatThrownBy(() -> r.encerrar(DEZEMBRO, null, JANEIRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A recorrência já está encerrada.");
    }

    @Test
    void encerrarSemUltimoMesERecusado() {
        Recorrencia r = salario().criar();

        assertThatThrownBy(() -> r.encerrar(null, null, DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe o último mês da recorrência.");
    }

    @Test
    void encerrarComFimFuturoAindaNaoEncerradaMudaOFim() {
        Recorrencia r = salario().periodo(JANEIRO, YearMonth.of(2027, 6)).criar();

        r.encerrar(YearMonth.of(2027, 3), null, DEZEMBRO);

        assertThat(r.getFim()).isEqualTo(YearMonth.of(2027, 3));
    }

    // ---------- auxiliares ----------

    private Conta conta(String nome, boolean arquivada) {
        return Conta.reconstituir(
                UUID.randomUUID(),
                ana,
                nome,
                TipoConta.CORRENTE,
                null,
                null,
                new BigDecimal("100.00"),
                LocalDate.of(2026, 12, 14),
                arquivada,
                Instant.now(clock));
    }

    private Conta arquivada(Conta c) {
        return Conta.reconstituir(
                c.getId(),
                c.getUserId(),
                c.getNome(),
                c.getTipo(),
                c.getInstituicao(),
                c.getProduto(),
                c.getSaldoInformado(),
                c.getDataReferencia(),
                true,
                c.getCriadoEm());
    }

    private Categoria categoria(String nome, TipoCategoria tipo, boolean arquivada) {
        return Categoria.reconstituir(UUID.randomUUID(), ana, nome, tipo, arquivada, Instant.now(clock));
    }

    private Categoria arquivada(Categoria c) {
        return Categoria.reconstituir(c.getId(), c.getUserId(), c.getNome(), c.getTipo(), true, c.getCriadoEm());
    }

    private NovaRecorrencia salario() {
        return new NovaRecorrencia();
    }

    /** Salário mensal de 4.000 no 5º dia útil, a partir de janeiro, mudando só o campo de cada teste. */
    private final class NovaRecorrencia {
        private String nome = "Salário";
        private TipoMovimento tipo = TipoMovimento.RECEITA;
        private String valor = "4000.00";
        private Conta conta = nubank;
        private Categoria categoria = salario;
        private Frequencia frequencia = Frequencia.MENSAL;
        private Integer mesDoAno;
        private RegraDeData regra = RegraDeData.diaUtil(5);
        private YearMonth inicio = JANEIRO;
        private YearMonth fim;

        NovaRecorrencia nome(String nome) {
            this.nome = nome;
            return this;
        }

        NovaRecorrencia tipo(TipoMovimento tipo) {
            this.tipo = tipo;
            return this;
        }

        NovaRecorrencia valor(String valor) {
            this.valor = valor;
            return this;
        }

        NovaRecorrencia conta(Conta conta) {
            this.conta = conta;
            return this;
        }

        NovaRecorrencia categoria(Categoria categoria) {
            this.categoria = categoria;
            return this;
        }

        NovaRecorrencia frequencia(Frequencia frequencia, Integer mesDoAno) {
            this.frequencia = frequencia;
            this.mesDoAno = mesDoAno;
            return this;
        }

        NovaRecorrencia regra(RegraDeData regra) {
            this.regra = regra;
            return this;
        }

        NovaRecorrencia periodo(YearMonth inicio, YearMonth fim) {
            this.inicio = inicio;
            this.fim = fim;
            return this;
        }

        Recorrencia criar() {
            return Recorrencia.criar(
                    ana,
                    nome,
                    tipo,
                    new BigDecimal(valor),
                    conta,
                    null,
                    categoria,
                    frequencia,
                    mesDoAno,
                    regra,
                    inicio,
                    fim,
                    DEZEMBRO,
                    clock);
        }
    }

    /** Arquivada ou não: desarquivar não resolveria. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void recusaContaDeInvestimento(boolean arquivada) {
        Conta cdb = Conta.reconstituir(
                UUID.randomUUID(),
                ana,
                "CDB",
                TipoConta.INVESTIMENTO,
                null,
                "CDB",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 12, 14),
                arquivada,
                Instant.now(clock));

        assertThatThrownBy(() -> salario().conta(cdb).criar())
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Escolha outra conta.");
    }
}
