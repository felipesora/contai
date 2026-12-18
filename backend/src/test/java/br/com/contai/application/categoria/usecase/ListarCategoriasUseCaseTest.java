package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import org.junit.jupiter.api.Test;

class ListarCategoriasUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ListarCategoriasUseCase listar =
            new ListarCategoriasUseCase(cenario.categorias, cenario.usuarioLogado);
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    @Test
    void ativasDoUsuarioEmOrdemDeTipoENome() {
        cenario.categoria("Salário", TipoCategoria.RECEITA);
        cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.categoria("Academia", TipoCategoria.DESPESA);
        arquivar.executar(cenario.categoria("Antiga", TipoCategoria.DESPESA));
        cenario.entrarComo(cenario.bia);
        cenario.categoria("Da Bia", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThat(listar.executar(false))
                .extracting(CategoriaDto::nome)
                .containsExactly("Academia", "Pets", "Salário");
    }

    @Test
    void soAsArquivadasDoUsuario() {
        cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(cenario.categoria("Bônus", TipoCategoria.RECEITA));
        arquivar.executar(cenario.categoria("Antiga", TipoCategoria.DESPESA));
        cenario.entrarComo(cenario.bia);
        arquivar.executar(cenario.categoria("Arquivada da Bia", TipoCategoria.DESPESA));
        cenario.entrarComo(cenario.ana);

        assertThat(listar.executar(true))
                .allMatch(CategoriaDto::arquivada)
                .extracting(CategoriaDto::nome)
                .containsExactly("Antiga", "Bônus");
    }

    @Test
    void semCategoriasDevolveListaVazia() {
        assertThat(listar.executar(false)).isEmpty();
        assertThat(listar.executar(true)).isEmpty();
    }
}
