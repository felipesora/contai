package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DesarquivarCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);
    private final DesarquivarCategoriaUseCase desarquivar =
            new DesarquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);
    private final ListarCategoriasUseCase listar =
            new ListarCategoriasUseCase(cenario.categorias, cenario.usuarioLogado);

    @Test
    void voltaParaAsAtivas() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(pets);

        desarquivar.executar(pets);

        assertThat(listar.executar(true)).isEmpty();
        assertThat(listar.executar(false)).singleElement().satisfies(c -> {
            assertThat(c.id()).isEqualTo(pets);
            assertThat(c.arquivada()).isFalse();
        });
    }

    @Test
    void categoriaAtivaE422() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> desarquivar.executar(pets))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria já está ativa.");
    }

    @Test
    void categoriaDeOutroUsuarioE404EContinuaArquivada() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(daBia);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> desarquivar.executar(daBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.categorias.guardada(daBia).orElseThrow().isArquivada())
                .isTrue();
    }
}
