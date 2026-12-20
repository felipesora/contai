package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.application.recorrencia.dto.PrevistosDto;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Hoje é 14/12/2026. O salário de dezembro, no 5º dia útil, caiu em 04/12 (o dia 05 é sábado, e a receita antecipa)
 * e está atrasado; o de janeiro cai em 07/01.
 */
class PrevistosDoMesUseCaseTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final PrevistosDoMesUseCase previstos = new PrevistosDoMesUseCase(
            cenario.recorrencias,
            cenario.ocorrencias,
            cenario.lancamentos,
            cenario.compras,
            cenario.contas,
            cenario.cartoes,
            cenario.faturas,
            cenario.categorias,
            cenario.usuarioLogado,
            cenario.calendario);
    private final CriarRecorrenciaUseCase criarRecorrencia = new CriarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.clock);
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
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
        salario = criarRecorrencia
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

    @Test
    void atrasadoEDoMesComONomeDaContaEDaCategoria() {
        PrevistosDto janeiro = previstos.executar(JANEIRO);

        assertThat(janeiro.atrasados())
                .extracting(PrevistoDto::mesReferencia, PrevistoDto::data, PrevistoDto::situacao)
                .containsExactly(tuple(MES_ATUAL, LocalDate.of(2026, 12, 4), SituacaoPrevisto.ATRASADO));
        PrevistoDto doMes = janeiro.doMes().getFirst();
        assertThat(janeiro.doMes()).hasSize(1);
        assertThat(doMes.recorrenciaId()).isEqualTo(salario);
        assertThat(doMes.data()).isEqualTo(LocalDate.of(2027, 1, 7));
        assertThat(doMes.situacao()).isEqualTo(SituacaoPrevisto.PREVISTO);
        assertThat(doMes.conta()).isEqualTo(new RecorrenciaDto.Conta(nubank, "Nubank", false));
        assertThat(doMes.categoria()).isEqualTo(new RecorrenciaDto.Categoria(categoria, "Salário"));
    }

    @Test
    void confirmadoMostraAContaDoLancamento() {
        UUID inter = cenario.conta("Inter", "0.00");
        UUID lancamento = lancar.executar(
                        inter, TipoLancamento.RECEITA, new BigDecimal("4100.00"), HOJE, null, null, false)
                .id();
        cenario.ocorrencias.salvar(Ocorrencia.reconstituir(
                UUID.randomUUID(), cenario.ana, salario, MES_ATUAL, lancamento, null, false, null, Instant.now()));

        PrevistosDto dezembro = previstos.executar(MES_ATUAL);

        assertThat(dezembro.atrasados()).isEmpty();
        PrevistoDto confirmado = dezembro.doMes().getFirst();
        assertThat(confirmado.situacao()).isEqualTo(SituacaoPrevisto.CONFIRMADO);
        assertThat(confirmado.lancamentoId()).isEqualTo(lancamento);
        assertThat(confirmado.valor()).isEqualByComparingTo("4100.00");
        assertThat(confirmado.conta()).isEqualTo(new RecorrenciaDto.Conta(inter, "Inter", false));
        assertThat(confirmado.categoria()).isNull();
    }

    @Test
    void naoMostraNadaDeOutroUsuario() {
        cenario.entrarComo(cenario.bia);

        PrevistosDto daBia = previstos.executar(JANEIRO);

        assertThat(daBia.atrasados()).isEmpty();
        assertThat(daBia.doMes()).isEmpty();
    }
}
