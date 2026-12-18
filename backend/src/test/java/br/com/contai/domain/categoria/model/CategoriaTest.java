package br.com.contai.domain.categoria.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CategoriaTest {

    private static final Instant AGORA = Instant.parse("2026-12-14T15:00:00Z");
    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();

    private Categoria pets() {
        return Categoria.criar(userId, "Pets", TipoCategoria.DESPESA, clock);
    }

    @Nested
    class Criar {

        @Test
        void nasceAtivaComNomeTipoEDono() {
            Categoria categoria = pets();

            assertThat(categoria.getId()).isNotNull();
            assertThat(categoria.getUserId()).isEqualTo(userId);
            assertThat(categoria.getNome()).isEqualTo("Pets");
            assertThat(categoria.getTipo()).isEqualTo(TipoCategoria.DESPESA);
            assertThat(categoria.isArquivada()).isFalse();
            assertThat(categoria.getCriadoEm()).isEqualTo(AGORA);
        }

        @Test
        void tiraOsEspacosDasPontas() {
            Categoria categoria = Categoria.criar(userId, "  Pets  ", TipoCategoria.DESPESA, clock);

            assertThat(categoria.getNome()).isEqualTo("Pets");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void exigeNome(String nome) {
            assertThatThrownBy(() -> Categoria.criar(userId, nome, TipoCategoria.DESPESA, clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Informe o nome da categoria.");
        }

        @Test
        void aceitaNomeDe100Caracteres() {
            Categoria categoria = Categoria.criar(userId, "a".repeat(100), TipoCategoria.DESPESA, clock);

            assertThat(categoria.getNome()).hasSize(100);
        }

        @Test
        void recusaNomeDeMaisDe100Caracteres() {
            assertThatThrownBy(() -> Categoria.criar(userId, "a".repeat(101), TipoCategoria.DESPESA, clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Use no máximo 100 caracteres.");
        }

        @Test
        void contaOTamanhoDepoisDeTirarOsEspacos() {
            Categoria categoria = Categoria.criar(userId, " " + "a".repeat(100) + " ", TipoCategoria.DESPESA, clock);

            assertThat(categoria.getNome()).hasSize(100);
        }

        @Test
        void exigeTipo() {
            assertThatThrownBy(() -> Categoria.criar(userId, "Pets", null, clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Informe o tipo da categoria.");
        }
    }

    @Nested
    class Renomear {

        @Test
        void trocaONomeEMantemOTipo() {
            Categoria categoria = pets();

            categoria.renomear("  Animais ");

            assertThat(categoria.getNome()).isEqualTo("Animais");
            assertThat(categoria.getTipo()).isEqualTo(TipoCategoria.DESPESA);
        }

        @Test
        void exigeNome() {
            Categoria categoria = pets();

            assertThatThrownBy(() -> categoria.renomear(" "))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("Informe o nome da categoria.");
            assertThat(categoria.getNome()).isEqualTo("Pets");
        }

        @Test
        void categoriaArquivadaPrecisaSerDesarquivadaAntes() {
            Categoria categoria = pets();
            categoria.arquivar();

            assertThatThrownBy(() -> categoria.renomear("Animais"))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria está arquivada. Desarquive para renomear.");
            assertThat(categoria.getNome()).isEqualTo("Pets");
        }
    }

    @Nested
    class ArquivarEDesarquivar {

        @Test
        void arquivaEDesarquiva() {
            Categoria categoria = pets();

            categoria.arquivar();
            assertThat(categoria.isArquivada()).isTrue();

            categoria.desarquivar();
            assertThat(categoria.isArquivada()).isFalse();
        }

        @Test
        void naoArquivaDuasVezes() {
            Categoria categoria = pets();
            categoria.arquivar();

            assertThatThrownBy(categoria::arquivar)
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria já está arquivada.");
        }

        @Test
        void naoDesarquivaCategoriaAtiva() {
            Categoria categoria = pets();

            assertThatThrownBy(categoria::desarquivar)
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A categoria já está ativa.");
        }
    }
}
