package br.com.contai.infra.categoria.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class, CategoriaRepositoryAdapter.class})
class CategoriaRepositoryAdapterTest {

    private static final Instant AGORA = Instant.parse("2026-12-14T15:00:00Z");
    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);

    @Autowired
    CategoriaRepository repository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TestEntityManager em;

    private UUID ana;
    private UUID bia;

    @BeforeEach
    void criarUsuarios() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
    }

    private UUID usuario(String email) {
        Usuario usuario = Usuario.cadastrar(email, email, "{bcrypt}x", clock);
        usuarioRepository.salvar(usuario);
        return usuario.getId();
    }

    private Categoria categoria(UUID userId, String nome, TipoCategoria tipo) {
        Categoria categoria = Categoria.criar(userId, nome, tipo, clock);
        repository.salvar(categoria);
        sincronizar();
        return categoria;
    }

    private Categoria arquivada(UUID userId, String nome, TipoCategoria tipo) {
        Categoria categoria = categoria(userId, nome, tipo);
        categoria.arquivar();
        repository.salvar(categoria);
        sincronizar();
        return categoria;
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @Test
    void salvaEDevolveTodosOsCampos() {
        Categoria salva = categoria(ana, "Pets", TipoCategoria.DESPESA);

        Categoria lida = repository.buscarPorId(salva.getId(), ana).orElseThrow();

        assertThat(lida.getUserId()).isEqualTo(ana);
        assertThat(lida.getNome()).isEqualTo("Pets");
        assertThat(lida.getTipo()).isEqualTo(TipoCategoria.DESPESA);
        assertThat(lida.isArquivada()).isFalse();
        assertThat(lida.getCriadoEm()).isEqualTo(AGORA);
    }

    @Test
    void categoriaDeOutroUsuarioNaoEEncontrada() {
        Categoria daAna = categoria(ana, "Pets", TipoCategoria.DESPESA);

        assertThat(repository.buscarPorId(daAna.getId(), bia)).isEmpty();
    }

    @Test
    void salvarDeNovoAtualizaACategoria() {
        Categoria categoria = categoria(ana, "Pets", TipoCategoria.DESPESA);

        categoria.renomear("Animais");
        categoria.arquivar();
        repository.salvar(categoria);
        sincronizar();

        Categoria lida = repository.buscarPorId(categoria.getId(), ana).orElseThrow();
        assertThat(lida.getNome()).isEqualTo("Animais");
        assertThat(lida.isArquivada()).isTrue();
    }

    @Test
    void buscarPorNomeNaoDiferenciaMaiusculasEIncluiArquivadas() {
        Categoria pets = arquivada(ana, "Pets", TipoCategoria.DESPESA);

        assertThat(repository.buscarPorNome(ana, TipoCategoria.DESPESA, "pETS"))
                .get()
                .satisfies(c -> {
                    assertThat(c.getId()).isEqualTo(pets.getId());
                    assertThat(c.isArquivada()).isTrue();
                });
    }

    @Test
    void buscarPorNomeFiltraTipoEUsuario() {
        categoria(ana, "Presentes", TipoCategoria.DESPESA);
        categoria(bia, "Pets", TipoCategoria.DESPESA);

        assertThat(repository.buscarPorNome(ana, TipoCategoria.RECEITA, "Presentes"))
                .isEmpty();
        assertThat(repository.buscarPorNome(ana, TipoCategoria.DESPESA, "Pets")).isEmpty();
    }

    @Test
    void listarAtivasTrazSoAsNaoArquivadasDoUsuarioEmOrdemDeTipoENome() {
        categoria(ana, "Salário", TipoCategoria.RECEITA);
        categoria(ana, "Pets", TipoCategoria.DESPESA);
        categoria(ana, "Academia", TipoCategoria.DESPESA);
        arquivada(ana, "Antiga", TipoCategoria.DESPESA);
        categoria(bia, "Da Bia", TipoCategoria.DESPESA);

        assertThat(repository.listarAtivas(ana))
                .extracting(Categoria::getNome)
                .containsExactly("Academia", "Pets", "Salário");
    }

    @Test
    void listarArquivadasTrazSoAsArquivadasDoUsuarioEmOrdemDeTipoENome() {
        categoria(ana, "Pets", TipoCategoria.DESPESA);
        arquivada(ana, "Bônus", TipoCategoria.RECEITA);
        arquivada(ana, "Antiga", TipoCategoria.DESPESA);
        arquivada(bia, "Arquivada da Bia", TipoCategoria.DESPESA);

        assertThat(repository.listarArquivadas(ana))
                .extracting(Categoria::getNome)
                .containsExactly("Antiga", "Bônus");
    }

    @Test
    void buscarPorIdsTrazArquivadasESoDoUsuario() {
        Categoria pets = categoria(ana, "Pets", TipoCategoria.DESPESA);
        Categoria antiga = arquivada(ana, "Antiga", TipoCategoria.DESPESA);
        Categoria daBia = categoria(bia, "Da Bia", TipoCategoria.DESPESA);

        assertThat(repository.buscarPorIds(List.of(pets.getId(), antiga.getId(), daBia.getId()), ana))
                .extracting(Categoria::getNome)
                .containsExactlyInAnyOrder("Pets", "Antiga");
    }

    @Test
    void buscarPorIdsSemIdsDevolveListaVazia() {
        assertThat(repository.buscarPorIds(List.of(), ana)).isEmpty();
    }

    @Test
    void excluiACategoria() {
        Categoria pets = categoria(ana, "Pets", TipoCategoria.DESPESA);

        repository.excluir(pets);
        sincronizar();

        assertThat(repository.buscarPorId(pets.getId(), ana)).isEmpty();
    }
}
