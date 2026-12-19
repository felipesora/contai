package br.com.contai.domain.categoria.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoriasIniciaisTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);

    @Test
    void temDezDespesasEQuatroReceitasComOsNomesDaAdr() {
        assertThat(CategoriasIniciais.NOMES.get(TipoCategoria.DESPESA))
                .containsExactly(
                        "Moradia",
                        "Mercado",
                        "Restaurantes e delivery",
                        "Transporte",
                        "Saúde",
                        "Educação",
                        "Lazer",
                        "Assinaturas",
                        "Compras pessoais",
                        "Impostos e taxas");
        assertThat(CategoriasIniciais.NOMES.get(TipoCategoria.RECEITA))
                .containsExactly("Salário", "Renda extra", "Rendimentos", "Presentes");
    }

    @Test
    void criaAs14ParaOUsuarioAtivasESemNomeRepetidoNoMesmoTipo() {
        UUID userId = UUID.randomUUID();

        List<Categoria> categorias = CategoriasIniciais.criarPara(userId, clock);

        assertThat(categorias).hasSize(14).allSatisfy(c -> {
            assertThat(c.getUserId()).isEqualTo(userId);
            assertThat(c.isArquivada()).isFalse();
            assertThat(c.getCriadoEm()).isEqualTo(Instant.now(clock));
        });
        assertThat(categorias).extracting(Categoria::getId).doesNotHaveDuplicates();
        // O índice único da V4 recusaria a lista inteira se dois nomes do mesmo tipo só mudassem na caixa
        assertThat(categorias)
                .extracting(c -> c.getTipo() + ":" + c.getNome().toLowerCase(Locale.ROOT))
                .doesNotHaveDuplicates();
    }

    @Test
    void cadaChamadaCriaCategoriasNovas() {
        UUID userId = UUID.randomUUID();

        List<Categoria> primeira = CategoriasIniciais.criarPara(userId, clock);
        List<Categoria> segunda = CategoriasIniciais.criarPara(userId, clock);

        assertThat(segunda)
                .extracting(Categoria::getId)
                .doesNotContainAnyElementsOf(
                        primeira.stream().map(Categoria::getId).toList());
    }
}
