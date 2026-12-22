package br.com.contai.application.categoria.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TotaisDoMesUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final TotaisDoMesUseCase totais = new TotaisDoMesUseCase(
            cenario.lancamentos, cenario.categorias, cenario.comprasPagas, cenario.usuarioLogado);

    private void lancar(UUID conta, TipoLancamento tipo, String valor, UUID categoria) {
        lancar.executar(conta, tipo, new BigDecimal(valor), HOJE, null, categoria, false);
    }

    private static Object nome(TotalDoMesDto total) {
        return total.categoria() == null ? null : total.categoria().nome();
    }

    @Test
    void somaPorCategoriaETipoComSemCategoriaPorUltimoEmCadaTipo() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        lancar(conta, TipoLancamento.DESPESA, "-300.00", mercado);
        lancar(conta, TipoLancamento.DESPESA, "-50.00", mercado);
        lancar(conta, TipoLancamento.DESPESA, "-20.00", lazer);
        lancar(conta, TipoLancamento.DESPESA, "-80.00", null);
        lancar(conta, TipoLancamento.RECEITA, "4000.00", salario);
        lancar(conta, TipoLancamento.RECEITA, "15.00", null);

        List<TotalDoMesDto> doMes = totais.executar(YearMonth.from(HOJE));

        assertThat(doMes)
                .extracting(
                        TotaisDoMesUseCaseTest::nome,
                        TotalDoMesDto::tipo,
                        t -> t.total().toPlainString())
                .containsExactly(
                        tuple("Lazer", TipoCategoria.DESPESA, "-20.00"),
                        tuple("Mercado", TipoCategoria.DESPESA, "-350.00"),
                        tuple(null, TipoCategoria.DESPESA, "-80.00"),
                        tuple("Salário", TipoCategoria.RECEITA, "4000.00"),
                        tuple(null, TipoCategoria.RECEITA, "15.00"));
    }

    @Test
    void ficamDeForaTransferenciaSaldoInicialOutroMesECategoriaSemLancamento() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        cenario.categoria("Sem uso", TipoCategoria.DESPESA);
        lancar(nubank, TipoLancamento.DESPESA, "-50.00", mercado);
        lancar.executar(
                nubank, TipoLancamento.DESPESA, new BigDecimal("-99.00"), HOJE.minusMonths(1), null, mercado, false);
        new CriarTransferenciaUseCase(
                        cenario.contasDoUsuario,
                        cenario.lancamentos,
                        cenario.recalculador,
                        cenario.calendario,
                        cenario.clock)
                .executar(nubank, inter, new BigDecimal("200.00"), HOJE, null, false, false);

        assertThat(totais.executar(YearMonth.from(HOJE)))
                .extracting(TotaisDoMesUseCaseTest::nome, t -> t.total().toPlainString())
                .containsExactly(tuple("Mercado", "-50.00"));
    }

    @Test
    void incluiContaArquivadaECategoriaArquivada() {
        UUID conta = cenario.conta("Antiga", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        lancar(conta, TipoLancamento.DESPESA, "-50.00", mercado);
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(conta);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(mercado);

        assertThat(totais.executar(YearMonth.from(HOJE))).singleElement().satisfies(t -> {
            assertThat(t.categoria().nome()).isEqualTo("Mercado");
            assertThat(t.categoria().arquivada()).isTrue();
            assertThat(t.total()).isEqualByComparingTo("-50.00");
        });
    }

    @Test
    void naoSomaLancamentoDeOutroUsuario() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Da Bia", "1000.00");
        lancar(contaDaBia, TipoLancamento.DESPESA, "-70.00", null);
        cenario.entrarComo(cenario.ana);

        assertThat(totais.executar(YearMonth.from(HOJE))).isEmpty();
    }
}
