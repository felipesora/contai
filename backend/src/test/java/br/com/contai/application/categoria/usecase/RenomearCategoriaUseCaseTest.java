package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.dto.CategoriaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RenomearCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final RenomearCategoriaUseCase renomear =
            new RenomearCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);
    private final ArquivarCategoriaUseCase arquivar =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    private String nomeGuardado(UUID categoriaId) {
        return cenario.categorias.guardada(categoriaId).orElseThrow().getNome();
    }

    @Test
    void trocaONomeEMantemOTipo() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        CategoriaDto renomeada = renomear.executar(pets, "Animais");

        assertThat(renomeada.nome()).isEqualTo("Animais");
        assertThat(renomeada.tipo()).isEqualTo(TipoCategoria.DESPESA);
        assertThat(nomeGuardado(pets)).isEqualTo("Animais");
    }

    @Test
    void trocarSoAsMaiusculasFunciona() {
        UUID mercado = cenario.categoria("mercado", TipoCategoria.DESPESA);

        renomear.executar(mercado, "Mercado");

        assertThat(nomeGuardado(mercado)).isEqualTo("Mercado");
    }

    @Test
    void recusaNomeDeOutraCategoriaDoMesmoTipo() {
        cenario.categoria("Animais", TipoCategoria.DESPESA);
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> renomear.executar(pets, "ANIMAIS"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma categoria de despesa com esse nome.");
        assertThat(nomeGuardado(pets)).isEqualTo("Pets");
    }

    @Test
    void avisaQuandoARepetidaEstaArquivada() {
        UUID animais = cenario.categoria("Animais", TipoCategoria.DESPESA);
        arquivar.executar(animais);
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> renomear.executar(pets, "animais"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(
                        "Já existe uma categoria de despesa arquivada com esse nome. Desarquive-a para usar de novo.");
    }

    @Test
    void aceitaONomeDeUmaCategoriaDeOutroTipo() {
        cenario.categoria("Presentes", TipoCategoria.RECEITA);
        UUID mimos = cenario.categoria("Mimos", TipoCategoria.DESPESA);

        renomear.executar(mimos, "Presentes");

        assertThat(nomeGuardado(mimos)).isEqualTo("Presentes");
    }

    @Test
    void categoriaArquivadaE422() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);
        arquivar.executar(pets);

        assertThatThrownBy(() -> renomear.executar(pets, "Animais"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria está arquivada. Desarquive para renomear.");
        assertThat(nomeGuardado(pets)).isEqualTo("Pets");
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoMuda() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> renomear.executar(daBia, "Invadida"))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(nomeGuardado(daBia)).isEqualTo("Pets");
    }
}
