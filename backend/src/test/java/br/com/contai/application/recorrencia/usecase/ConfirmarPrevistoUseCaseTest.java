package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Hoje é 14/12/2026. O salário começa em dezembro: o de dezembro caiu em 04/12 e está atrasado; o de janeiro cai em
 * 07/01/2027. A conta Nubank foi criada hoje com saldo de 100,00, então hoje é a data de referência dela.
 */
class ConfirmarPrevistoUseCaseTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final ConfirmarPrevistoUseCase confirmar = new ConfirmarPrevistoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.ocorrencias,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);

    private UUID nubank;
    private UUID categoria;
    private UUID salario;

    @BeforeEach
    void criarSalario() {
        nubank = cenario.conta("Nubank", "100.00");
        categoria = cenario.categoria("Salário", TipoCategoria.RECEITA);
        salario = new CriarRecorrenciaUseCase(
                        cenario.recorrenciasDoUsuario,
                        cenario.destinosDoUsuario,
                        cenario.categoriasDoUsuario,
                        cenario.recorrencias,
                        cenario.clock)
                .executar(
                        "Salário",
                        TipoMovimento.RECEITA,
                        new BigDecimal("4000.00"),
                        nubank,
                        null,
                        categoria,
                        Frequencia.MENSAL,
                        null,
                        RegraDeData.diaUtil(5),
                        MES_ATUAL,
                        null)
                .id();
    }

    private LancamentoDto confirmar(YearMonth mes, String valor, LocalDate data, UUID conta, boolean incluido) {
        return confirmar.executar(salario, mes, new BigDecimal(valor), data, conta, incluido);
    }

    // ---------- confirmar ----------

    @Test
    void criaAReceitaComONomeEACategoriaDaRecorrencia() {
        LancamentoDto dto = confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false);

        Lancamento lancamento = cenario.lancamentos.todos().stream()
                .filter(l -> l.getId().equals(dto.id()))
                .findFirst()
                .orElseThrow();
        assertThat(lancamento.getTipo()).isEqualTo(TipoLancamento.RECEITA);
        assertThat(lancamento.getDescricao()).isEqualTo("Salário");
        assertThat(lancamento.getCategoriaId()).isEqualTo(categoria);
        assertThat(lancamento.getContaId()).isEqualTo(nubank);
        assertThat(dto.categoria().id()).isEqualTo(categoria);
        assertThat(ocorrencia(MES_ATUAL).getLancamentoId()).isEqualTo(dto.id());
    }

    @Test
    void corrigirValorDataEContaNaoMudaOCadastro() {
        UUID inter = cenario.conta("Inter", "0.00");

        LancamentoDto dto = confirmar(MES_ATUAL, "4100.00", LocalDate.of(2026, 12, 10), inter, false);

        assertThat(dto.valor()).isEqualByComparingTo("4100.00");
        assertThat(dto.data()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(dto.contaId()).isEqualTo(inter);
        Recorrencia cadastro = cenario.recorrencias.guardada(salario).orElseThrow();
        assertThat(cadastro.getValor()).isEqualByComparingTo("4000.00");
        assertThat(cadastro.getContaId()).isEqualTo(nubank);
    }

    @Test
    void confirmarAntesDaDataPrevista() {
        LancamentoDto dto = confirmar(JANEIRO, "4000.00", HOJE, nubank, false);

        assertThat(dto.data()).isEqualTo(HOJE);
        assertThat(ocorrencia(JANEIRO).isConfirmada()).isTrue();
    }

    @Test
    void confirmarComACategoriaArquivadaDepoisDoCadastro() {
        Categoria guardada =
                cenario.categorias.buscarPorId(categoria, cenario.ana).orElseThrow();
        guardada.arquivar();
        cenario.categorias.salvar(guardada);

        LancamentoDto dto = confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false);

        assertThat(dto.categoria().id()).isEqualTo(categoria);
    }

    @Test
    void confirmarMantemADataAjustada() {
        new AjustarDataPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias)
                .executar(salario, JANEIRO, LocalDate.of(2027, 1, 11));

        confirmar(JANEIRO, "4000.00", HOJE, nubank, false);

        assertThat(ocorrencia(JANEIRO).getDataAjustada()).isEqualTo(LocalDate.of(2027, 1, 11));
    }

    @Test
    void recorrenciaEncerradaAindaConfirmaUmMesDela() {
        Recorrencia r = cenario.recorrencias.guardada(salario).orElseThrow();
        r.encerrar(MES_ATUAL, null, MES_ATUAL);
        cenario.recorrencias.salvar(r);

        confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false);

        assertThat(ocorrencia(MES_ATUAL).isConfirmada()).isTrue();
    }

    // ---------- saldo informado (ADR 0022) ----------

    @Test
    void naDataDeReferenciaSemIncluirOSaldoSobe() {
        confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false);

        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("4100.00");
    }

    @Test
    void naDataDeReferenciaIncluidoNoSaldoInformadoNaoContaDuasVezes() {
        confirmar(MES_ATUAL, "4000.00", HOJE, nubank, true);

        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("100.00");
        assertThat(cenario.saldoInicial(nubank).getValor()).isEqualByComparingTo("-3900.00");
    }

    // ---------- 422 ----------

    @Test
    void confirmarDeNovoE422ENaoCriaOutroLancamento() {
        confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false);
        int antes = cenario.lancamentos.todos().size();

        recusado(() -> confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false), "Este mês já foi confirmado.");
        assertThat(cenario.lancamentos.todos()).hasSize(antes);
    }

    @Test
    void confirmarPuladoE422() {
        pular.executar(salario, JANEIRO);

        recusado(
                () -> confirmar(JANEIRO, "4000.00", HOJE, nubank, false),
                "Este mês foi pulado. Desfaça o pulo para confirmar.");
        assertThat(ocorrencia(JANEIRO).isConfirmada()).isFalse();
    }

    @Test
    void dataFuturaE422() {
        recusadoSemGravar(() -> confirmar(JANEIRO, "4000.00", HOJE.plusDays(1), nubank, false));
    }

    @Test
    void valorComSinalErradoE422() {
        recusadoSemGravar(() -> confirmar(MES_ATUAL, "-4000.00", HOJE, nubank, false));
        recusadoSemGravar(() -> confirmar(MES_ATUAL, "0.00", HOJE, nubank, false));
    }

    @Test
    void contaArquivadaE422() {
        Conta conta = cenario.contas.buscarPorId(nubank, cenario.ana).orElseThrow();
        conta.arquivar();
        cenario.contas.salvar(conta);

        recusadoSemGravar(() -> confirmar(MES_ATUAL, "4000.00", HOJE, nubank, false));
    }

    // ---------- 404 ----------

    @Test
    void mesForaDaRecorrenciaE404() {
        assertThatThrownBy(() -> confirmar(MES_ATUAL.minusMonths(1), "4000.00", HOJE, nubank, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void recorrenciaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Da Bia", "0.00");

        assertThatThrownBy(() -> confirmar(MES_ATUAL, "4000.00", HOJE, contaDaBia, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Da Bia", "0.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> confirmar(MES_ATUAL, "4000.00", HOJE, contaDaBia, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.saldo(contaDaBia)).isEqualByComparingTo("0.00");
    }

    // ---------- auxiliares ----------

    private Ocorrencia ocorrencia(YearMonth mes) {
        return cenario.ocorrencias.buscar(salario, mes, cenario.ana).orElseThrow();
    }

    private static void recusado(Executable confirmacao, String mensagem) {
        assertThatThrownBy(confirmacao::execute)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }

    /** 422, e nada gravado: só o SALDO_INICIAL na conta, e nenhuma ocorrência. */
    private void recusadoSemGravar(Executable confirmacao) {
        assertThatThrownBy(confirmacao::execute).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.lancamentosDaConta(nubank)).hasSize(1);
        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    @Test
    void confirmarEmContaDeInvestimentoE422ENaoLancaNada() {
        UUID cdb = cenario.contaDeInvestimento("CDB", "0.00");
        int antes = cenario.lancamentos.todos().size();

        assertThatThrownBy(() -> confirmar(MES_ATUAL, "4000.00", HOJE, cdb, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Use aplicação ou resgate.");
        assertThat(cenario.lancamentos.todos()).hasSize(antes);
    }
}
