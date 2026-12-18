package br.com.contai.application.categoria.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExcluirCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ExcluirCategoriaUseCase excluir =
            new ExcluirCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias, cenario.lancamentos);
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    @Test
    void semLancamentosExclui() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        excluir.executar(pets);

        assertThat(cenario.categorias.guardada(pets)).isEmpty();
    }

    @Test
    void comLancamentosE422SugerindoArquivarENaoExclui() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, mercado, false);

        assertThatThrownBy(() -> excluir.executar(mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria tem lançamentos. Arquive-a para tirar das opções.");
        assertThat(cenario.categorias.guardada(mercado)).isPresent();
    }

    @Test
    void lancamentoSemCategoriaNaoImpedeExcluir() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, null, false);
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        excluir.executar(pets);

        assertThat(cenario.categorias.guardada(pets)).isEmpty();
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoExclui() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> excluir.executar(daBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.categorias.guardada(daBia)).isPresent();
    }
}
