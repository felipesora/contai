package br.com.contai.application.categoria.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.Categoria;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CriadorCategoriasIniciaisTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriadorCategoriasIniciais criador = new CriadorCategoriasIniciais(cenario.categorias, cenario.clock);

    @Test
    void gravaAListaParaOUsuarioRecebidoENaoParaQuemEstaLogado() {
        // Na aprovação, quem está logado é o ADMIN; a lista é de quem foi aprovado
        UUID aprovado = cenario.bia;

        criador.criarPara(aprovado);

        assertThat(cenario.categorias.listarAtivas(aprovado)).hasSize(14);
        assertThat(cenario.categorias.listarAtivas(cenario.ana)).isEmpty();
        assertThat(cenario.categorias.guardadas())
                .extracting(Categoria::getUserId)
                .containsOnly(aprovado);
    }
}
