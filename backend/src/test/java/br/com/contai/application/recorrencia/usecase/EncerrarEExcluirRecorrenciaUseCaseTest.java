package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Hoje é 14/12/2026, e o salário começa em dezembro. */
class EncerrarEExcluirRecorrenciaUseCaseTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);

    private final CenarioContas cenario = new CenarioContas();
    private final EncerrarRecorrenciaUseCase encerrar = new EncerrarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.ocorrencias);
    private final ExcluirRecorrenciaUseCase excluir =
            new ExcluirRecorrenciaUseCase(cenario.recorrenciasDoUsuario, cenario.recorrencias, cenario.ocorrencias);
    private final ConfirmarPrevistoUseCase confirmar = new ConfirmarPrevistoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.ocorrencias,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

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

    private void confirmar(YearMonth mes) {
        confirmar.executar(salario, mes, new BigDecimal("4000.00"), HOJE, nubank, false);
    }

    // ---------- encerrar ----------

    @Test
    void encerrarGravaOFimEDevolveARecorrencia() {
        RecorrenciaDto dto = encerrar.executar(salario, MARCO);

        assertThat(dto.fim()).isEqualTo(MARCO);
        assertThat(dto.encerrada()).isFalse();
        assertThat(dto.conta().id()).isEqualTo(nubank);
        assertThat(dto.categoria().id()).isEqualTo(categoria);
        assertThat(cenario.recorrencias.guardada(salario).orElseThrow().getFim())
                .isEqualTo(MARCO);
    }

    @Test
    void encerrarNoMesPassadoDeixaAEncerrada() {
        cenario.recorrencias.salvar(comInicio(MES_ATUAL.minusMonths(3)));

        RecorrenciaDto dto = encerrar.executar(salario, MES_ATUAL.minusMonths(1));

        assertThat(dto.encerrada()).isTrue();
    }

    @Test
    void encerrarNoMesDoUltimoConfirmadoFunciona() {
        confirmar(JANEIRO);

        assertThat(encerrar.executar(salario, JANEIRO).fim()).isEqualTo(JANEIRO);
    }

    @Test
    void encerrarAntesDoUltimoConfirmadoE422() {
        confirmar(JANEIRO);

        assertThatThrownBy(() -> encerrar.executar(salario, MES_ATUAL))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O último mês não pode ser antes de 01/2027, que já foi confirmado.");
        assertThat(cenario.recorrencias.guardada(salario).orElseThrow().getFim())
                .isNull();
    }

    @Test
    void encerrarAntesDoInicioE422() {
        assertThatThrownBy(() -> encerrar.executar(salario, MES_ATUAL.minusMonths(1)))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void encerrarJaEncerradaE422() {
        cenario.recorrencias.salvar(comInicio(MES_ATUAL.minusMonths(3)));
        encerrar.executar(salario, MES_ATUAL.minusMonths(1));

        assertThatThrownBy(() -> encerrar.executar(salario, MES_ATUAL.minusMonths(2)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A recorrência já está encerrada.");
    }

    @Test
    void encerrarDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);

        assertThatThrownBy(() -> encerrar.executar(salario, MARCO)).isInstanceOf(RecursoNaoEncontradoException.class);
        cenario.entrarComo(cenario.ana);
        assertThat(cenario.recorrencias.guardada(salario).orElseThrow().getFim())
                .isNull();
    }

    // ---------- excluir ----------

    @Test
    void excluirSemNadaConfirmado() {
        new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias).executar(salario, JANEIRO);

        excluir.executar(salario);

        assertThat(cenario.recorrencias.guardada(salario)).isEmpty();
    }

    @Test
    void excluirComConfirmadoE422SugerindoEncerrar() {
        confirmar(MES_ATUAL);

        assertThatThrownBy(() -> excluir.executar(salario))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Encerre-a");
        assertThat(cenario.recorrencias.guardada(salario)).isPresent();
    }

    @Test
    void excluirDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);

        assertThatThrownBy(() -> excluir.executar(salario)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.recorrencias.guardada(salario)).isPresent();
    }

    /** A API só cria a partir do mês atual; aqui o salário passa a ter começado antes. */
    private Recorrencia comInicio(YearMonth inicio) {
        Recorrencia r = cenario.recorrencias.guardada(salario).orElseThrow();
        return Recorrencia.reconstituir(
                r.getId(),
                r.getUserId(),
                r.getContaId(),
                null,
                r.getCategoriaId(),
                r.getNome(),
                r.getTipo(),
                r.getValor(),
                r.getFrequencia(),
                r.getMesDoAno(),
                r.getRegra(),
                inicio,
                r.getFim(),
                r.getCriadoEm());
    }

    @Test
    void recorrenciaAntigaEmContaDeInvestimentoEncerraEExclui() {
        cenario.virarInvestimento(nubank);

        assertThat(encerrar.executar(salario, MARCO).fim()).isEqualTo(MARCO);
        excluir.executar(salario);

        assertThat(cenario.recorrencias.guardada(salario)).isEmpty();
    }
}
