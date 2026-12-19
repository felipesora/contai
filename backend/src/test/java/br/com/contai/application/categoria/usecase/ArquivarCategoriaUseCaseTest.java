package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArquivarCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);
    private final ListarCategoriasUseCase listar =
            new ListarCategoriasUseCase(cenario.categorias, cenario.usuarioLogado);

    @Test
    void saiDasAtivasEVaiParaAsArquivadas() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        arquivar.executar(pets);

        assertThat(listar.executar(false)).isEmpty();
        assertThat(listar.executar(true))
                .singleElement()
                .satisfies(c -> assertThat(c.id()).isEqualTo(pets));
    }

    @Test
    void categoriaJaArquivadaE422() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(pets);

        assertThatThrownBy(() -> arquivar.executar(pets))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria já está arquivada.");
    }

    @Test
    void categoriaDeOutroUsuarioE404EContinuaAtiva() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> arquivar.executar(daBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.categorias.guardada(daBia).orElseThrow().isArquivada())
                .isFalse();
    }

    @Test
    void categoriaInexistenteE404() {
        assertThatThrownBy(() -> arquivar.executar(UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Categoria não encontrada.");
    }
}
