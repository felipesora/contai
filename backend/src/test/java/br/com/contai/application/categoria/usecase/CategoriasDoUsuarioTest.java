package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** {@code buscarAtiva} é para a #126: categoria escolhida num lançamento novo. */
class CategoriasDoUsuarioTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    @Test
    void buscarAtivaDevolveACategoria() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        assertThat(cenario.categoriasDoUsuario.buscarAtiva(pets).getNome()).isEqualTo("Pets");
    }

    @Test
    void buscarAtivaRecusaArquivada() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(pets);

        assertThatThrownBy(() -> cenario.categoriasDoUsuario.buscarAtiva(pets))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria está arquivada.");
    }

    @Test
    void buscarAtivaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> cenario.categoriasDoUsuario.buscarAtiva(daBia))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
