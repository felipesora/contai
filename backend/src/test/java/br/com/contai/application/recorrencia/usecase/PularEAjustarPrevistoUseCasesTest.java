package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Pular, desfazer o pulo e ajustar a data de um mês de referência. Hoje é 14/12/2026. */
class PularEAjustarPrevistoUseCasesTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);
    private final DesfazerPuloUseCase desfazer =
            new DesfazerPuloUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);
    private final AjustarDataPrevistoUseCase ajustar =
            new AjustarDataPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);

    private UUID conta;
    private UUID salario;

    @BeforeEach
    void criarSalario() {
        conta = cenario.conta("Nubank", "100.00");
        salario = guardar(cenario.ana, conta, Frequencia.MENSAL, null, MES_ATUAL, null);
    }

    // ---------- pular ----------

    @Test
    void pularGravaALinhaDaqueleMes() {
        pular.executar(salario, JANEIRO);

        Ocorrencia linha = unica();
        assertThat(linha.getRecorrenciaId()).isEqualTo(salario);
        assertThat(linha.getUserId()).isEqualTo(cenario.ana);
        assertThat(linha.getMesReferencia()).isEqualTo(JANEIRO);
        assertThat(linha.isPulada()).isTrue();
    }

    @Test
    void pularDeNovoNaoCriaOutraLinha() {
        pular.executar(salario, JANEIRO);
        pular.executar(salario, JANEIRO);

        assertThat(cenario.ocorrencias.todas()).hasSize(1);
    }

    @Test
    void pularConfirmadoE422() {
        cenario.ocorrencias.salvar(Ocorrencia.reconstituir(
                UUID.randomUUID(), cenario.ana, salario, JANEIRO, UUID.randomUUID(), null, false, null, Instant.now()));

        assertThatThrownBy(() -> pular.executar(salario, JANEIRO)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(unica().isPulada()).isFalse();
    }

    @Test
    void pularRecorrenciaEncerradaEPermitidoParaResolverAtrasado() {
        UUID encerrada =
                guardar(cenario.ana, conta, Frequencia.MENSAL, null, YearMonth.of(2026, 6), YearMonth.of(2026, 10));

        pular.executar(encerrada, YearMonth.of(2026, 10));

        assertThat(unica().isPulada()).isTrue();
    }

    // ---------- desfazer ----------

    @Test
    void desfazerOPuloMantemALinhaSemPulo() {
        pular.executar(salario, JANEIRO);

        desfazer.executar(salario, JANEIRO);

        assertThat(unica().isPulada()).isFalse();
    }

    @Test
    void desfazerSemPuloNaoGravaNada() {
        desfazer.executar(salario, JANEIRO);

        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    // ---------- ajustar a data ----------

    @Test
    void ajustarGravaADataEVoltarParaARegraTiraODia() {
        ajustar.executar(salario, JANEIRO, LocalDate.of(2027, 1, 11));
        assertThat(unica().getDataAjustada()).isEqualTo(LocalDate.of(2027, 1, 11));

        ajustar.executar(salario, JANEIRO, null);
        assertThat(unica().getDataAjustada()).isNull();
    }

    @Test
    void voltarParaARegraSemLinhaNaoGravaNada() {
        ajustar.executar(salario, JANEIRO, null);

        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    @Test
    void ajustarPuladoE422() {
        pular.executar(salario, JANEIRO);

        assertThatThrownBy(() -> ajustar.executar(salario, JANEIRO, LocalDate.of(2027, 1, 11)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(unica().getDataAjustada()).isNull();
    }

    @Test
    void ajustarAMaisDeUmMesE422ENaoGrava() {
        assertThatThrownBy(() -> ajustar.executar(salario, JANEIRO, LocalDate.of(2027, 3, 1)))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    // ---------- 404 ----------

    @Test
    void mesAntesDoInicioE404() {
        assertThatThrownBy(() -> pular.executar(salario, MES_ATUAL.minusMonths(1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> desfazer.executar(salario, MES_ATUAL.minusMonths(1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> ajustar.executar(salario, MES_ATUAL.minusMonths(1), null))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void mesDepoisDoFimE404() {
        UUID comFim = guardar(cenario.ana, conta, Frequencia.MENSAL, null, MES_ATUAL, JANEIRO);

        assertThatThrownBy(() -> pular.executar(comFim, JANEIRO.plusMonths(1)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void outroMesNaAnualE404() {
        UUID ipva = guardar(cenario.ana, conta, Frequencia.ANUAL, 3, MES_ATUAL, null);

        assertThatThrownBy(() -> pular.executar(ipva, JANEIRO)).isInstanceOf(RecursoNaoEncontradoException.class);
        pular.executar(ipva, YearMonth.of(2027, 3));
        assertThat(unica().getMesReferencia()).isEqualTo(YearMonth.of(2027, 3));
    }

    @Test
    void recorrenciaDeOutroUsuarioE404ENaoGrava() {
        cenario.entrarComo(cenario.bia);

        assertThatThrownBy(() -> pular.executar(salario, JANEIRO)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> ajustar.executar(salario, JANEIRO, LocalDate.of(2027, 1, 11)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.ocorrencias.todas()).isEmpty();
    }

    // ---------- auxiliares ----------

    private Ocorrencia unica() {
        assertThat(cenario.ocorrencias.todas()).hasSize(1);
        return cenario.ocorrencias.todas().getFirst();
    }

    /** Direto no repositório, para ter início ou fim no passado. */
    private UUID guardar(
            UUID dono, UUID contaId, Frequencia frequencia, Integer mesDoAno, YearMonth inicio, YearMonth fim) {
        Recorrencia r = Recorrencia.reconstituir(
                UUID.randomUUID(),
                dono,
                contaId,
                null,
                null,
                "Salário",
                TipoMovimento.RECEITA,
                new BigDecimal("4000.00"),
                frequencia,
                mesDoAno,
                RegraDeData.diaUtil(5),
                inicio,
                fim,
                Instant.parse("2026-12-01T12:00:00Z"));
        cenario.recorrencias.salvar(r);
        return r.getId();
    }

    @Test
    void recorrenciaAntigaEmContaDeInvestimentoPodeSerPulada() {
        cenario.virarInvestimento(conta);

        pular.executar(salario, JANEIRO);

        assertThat(cenario.ocorrencias.buscar(salario, JANEIRO, cenario.ana))
                .hasValueSatisfying(o -> assertThat(o.isPulada()).isTrue());
    }
}
