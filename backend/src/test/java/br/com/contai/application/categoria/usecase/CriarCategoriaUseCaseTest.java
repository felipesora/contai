package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CriarCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarCategoriaUseCase criar = new CriarCategoriaUseCase(
            cenario.categoriasDoUsuario, cenario.categorias, cenario.usuarioLogado, cenario.clock);
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    @Test
    void criaParaOUsuarioLogadoEDevolveACategoria() {
        CategoriaDto criada = criar.executar(" Pets ", TipoCategoria.DESPESA);

        assertThat(criada.nome()).isEqualTo("Pets");
        assertThat(criada.tipo()).isEqualTo(TipoCategoria.DESPESA);
        assertThat(criada.arquivada()).isFalse();
        assertThat(cenario.categorias.guardada(criada.id()).orElseThrow().getUserId())
                .isEqualTo(cenario.ana);
    }

    @Test
    void recusaNomeRepetidoNoMesmoTipoComOutraCaixa() {
        criar.executar("Pets", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> criar.executar("  pETS ", TipoCategoria.DESPESA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma categoria de despesa com esse nome.");
    }

    @Test
    void avisaQuandoARepetidaEstaArquivada() {
        UUID pets = criar.executar("Pets", TipoCategoria.DESPESA).id();
        arquivar.executar(pets);

        assertThatThrownBy(() -> criar.executar("pets", TipoCategoria.DESPESA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(
                        "Já existe uma categoria de despesa arquivada com esse nome. Desarquive-a para usar de novo.");
    }

    @Test
    void aceitaOMesmoNomeEmTiposDiferentes() {
        criar.executar("Presentes", TipoCategoria.DESPESA);

        CategoriaDto receita = criar.executar("Presentes", TipoCategoria.RECEITA);

        assertThat(receita.tipo()).isEqualTo(TipoCategoria.RECEITA);
    }

    @Test
    void aceitaOMesmoNomeDeUmaCategoriaDeOutroUsuario() {
        cenario.entrarComo(cenario.bia);
        criar.executar("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        CategoriaDto daAna = criar.executar("Pets", TipoCategoria.DESPESA);

        assertThat(cenario.categorias.guardada(daAna.id())).isPresent();
    }

    @Test
    void naoGravaComNomeVazio() {
        assertThatThrownBy(() -> criar.executar(" ", TipoCategoria.DESPESA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe o nome da categoria.");
        assertThat(cenario.categorias.listarAtivas(cenario.ana)).isEmpty();
    }
}
