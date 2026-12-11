package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import jakarta.persistence.PersistenceException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * UsuarioRepositoryAdapter contra o Postgres do Testcontainers, com as migrations do Flyway aplicadas.
 * Subir o contexto já confere as colunas (ddl-auto=validate).
 *
 * <p>Cada teste roda numa transação desfeita no fim. Depois de salvar, {@link #sincronizar()} grava no
 * banco e limpa o cache do Hibernate: sem isso, a busca devolveria o objeto da memória e o teste não
 * provaria que as colunas foram gravadas e lidas.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class})
class UsuarioRepositoryAdapterTest {

    // Segundos cheios: o Postgres guarda microssegundos, e um Instant com nanossegundos não voltaria igual
    private static final Instant T0 = Instant.parse("2026-01-01T08:00:00Z");

    @Autowired
    UsuarioRepository repository;

    @Autowired
    TestEntityManager em;

    private static Clock em(Instant instante) {
        return Clock.fixed(instante, ZoneOffset.UTC);
    }

    private static Usuario cadastrar(String nome, String email, Instant quando) {
        return Usuario.cadastrar(nome, email, "{bcrypt}hash-de-" + nome, em(quando));
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @Test
    void salvarCriaEBuscarPorIdDevolveTodosOsCampos() {
        Usuario ana = cadastrar("Ana", "ana@exemplo.com", T0);

        repository.salvar(ana);
        sincronizar();

        assertThat(repository.buscarPorId(ana.getId()))
                .get()
                .usingRecursiveComparison()
                .isEqualTo(ana);
    }

    @Test
    void buscarPorIdInexistenteDevolveVazio() {
        assertThat(repository.buscarPorId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void salvarAtualizaOUsuarioExistenteSemCriarOutraLinha() {
        Usuario ana = cadastrar("Ana", "ana@exemplo.com", T0);
        repository.salvar(ana);
        sincronizar();

        Usuario carregada = repository.buscarPorId(ana.getId()).orElseThrow();
        for (int i = 0; i < 5; i++) {
            carregada.registrarFalhaLogin(em(T0.plusSeconds(60)));
        }
        carregada.trocarSenha("{bcrypt}hash-novo");
        repository.salvar(carregada);
        sincronizar();

        Usuario relida = repository.buscarPorId(ana.getId()).orElseThrow();
        assertThat(relida).usingRecursiveComparison().isEqualTo(carregada);
        assertThat(relida.getTentativasFalhas()).isEqualTo(5);
        assertThat(relida.getBloqueadoAte()).isEqualTo(T0.plusSeconds(60).plus(Duration.ofMinutes(15)));
        assertThat(relida.getVersaoToken()).isEqualTo(1);
        assertThat(relida.getHashSenha()).isEqualTo("{bcrypt}hash-novo");
        assertThat(contarUsuarios()).isEqualTo(1);
    }

    @Test
    void aprovarGravaQuemAprovouEQuando() {
        // aprovado_por é chave estrangeira para usuario: o ADMIN precisa existir no banco
        Usuario admin = Usuario.criarAdminInicial("admin@exemplo.com", "{bcrypt}admin", em(T0));
        Usuario ana = cadastrar("Ana", "ana@exemplo.com", T0.plusSeconds(1));
        repository.salvar(admin);
        repository.salvar(ana);
        sincronizar();

        Usuario pendente = repository.buscarPorId(ana.getId()).orElseThrow();
        pendente.aprovar(admin.getId(), em(T0.plusSeconds(3600)));
        repository.salvar(pendente);
        sincronizar();

        Usuario aprovada = repository.buscarPorId(ana.getId()).orElseThrow();
        assertThat(aprovada.getSituacao()).isEqualTo(Situacao.APROVADO);
        assertThat(aprovada.getAprovadoPor()).isEqualTo(admin.getId());
        assertThat(aprovada.getAprovadoEm()).isEqualTo(T0.plusSeconds(3600));
    }

    @Test
    void papelESituacaoSaoGravadosComoTextoQueOCheckDoBancoAceita() {
        Usuario admin = Usuario.criarAdminInicial("admin@exemplo.com", "{bcrypt}admin", em(T0));
        repository.salvar(admin);
        sincronizar();

        Object[] linha = (Object[]) em.getEntityManager()
                .createNativeQuery("select papel, situacao from usuario where id = :id")
                .setParameter("id", admin.getId())
                .getSingleResult();

        assertThat(linha).containsExactly("ADMIN", "APROVADO");
    }

    @Test
    void buscarPorEmailNaoDiferenciaMaiusculas() {
        Usuario ana = cadastrar("Ana", "ana@exemplo.com", T0);
        repository.salvar(ana);
        sincronizar();

        assertThat(repository.buscarPorEmail("ANA@Exemplo.COM"))
                .get()
                .extracting(Usuario::getId)
                .isEqualTo(ana.getId());
        assertThat(repository.buscarPorEmail("outra@exemplo.com")).isEmpty();
    }

    @Test
    void existePorEmailNaoDiferenciaMaiusculas() {
        repository.salvar(cadastrar("Ana", "ana@exemplo.com", T0));
        sincronizar();

        assertThat(repository.existePorEmail("Ana@Exemplo.com")).isTrue();
        assertThat(repository.existePorEmail("outra@exemplo.com")).isFalse();
    }

    @Test
    void oBancoRecusaOMesmoEmailComOutraCaixa() {
        // Última barreira contra duas pessoas se cadastrando ao mesmo tempo: o existePorEmail do
        // CadastrarUseCase não pega essa corrida, o índice único em lower(email) pega.
        repository.salvar(cadastrar("Ana", "ana@exemplo.com", T0));
        sincronizar();

        Usuario copia = Usuario.reconstituir(
                UUID.randomUUID(),
                "ANA@EXEMPLO.COM",
                "Outra Ana",
                "{bcrypt}x",
                false,
                0,
                null,
                Papel.USUARIO,
                Situacao.PENDENTE,
                0,
                null,
                null,
                T0);
        repository.salvar(copia);

        assertThatThrownBy(() -> em.flush())
                .isInstanceOf(PersistenceException.class)
                .rootCause()
                .hasMessageContaining("usuario_email_lower_key");
    }

    @Test
    void existeAdminSoDepoisDeSalvarUmAdmin() {
        repository.salvar(cadastrar("Ana", "ana@exemplo.com", T0));
        sincronizar();
        assertThat(repository.existeAdmin()).isFalse();

        repository.salvar(Usuario.criarAdminInicial("admin@exemplo.com", "{bcrypt}admin", em(T0)));
        sincronizar();
        assertThat(repository.existeAdmin()).isTrue();
    }

    @Test
    void listarTodosOrdenaDoCadastroMaisAntigoParaOMaisRecente() {
        // Salvos fora de ordem de propósito
        repository.salvar(cadastrar("Bia", "bia@exemplo.com", T0.plusSeconds(7200)));
        repository.salvar(cadastrar("Ana", "ana@exemplo.com", T0));
        repository.salvar(cadastrar("Caio", "caio@exemplo.com", T0.plusSeconds(3600)));
        sincronizar();

        assertThat(repository.listarTodos()).extracting(Usuario::getNome).containsExactly("Ana", "Caio", "Bia");
    }

    @Test
    void listarPorSituacaoFiltraEOrdena() {
        Usuario admin = Usuario.criarAdminInicial("admin@exemplo.com", "{bcrypt}admin", em(T0));
        Usuario bia = cadastrar("Bia", "bia@exemplo.com", T0.plusSeconds(7200));
        Usuario ana = cadastrar("Ana", "ana@exemplo.com", T0.plusSeconds(60));
        Usuario caio = cadastrar("Caio", "caio@exemplo.com", T0.plusSeconds(3600));
        caio.aprovar(admin.getId(), em(T0.plusSeconds(9000)));
        repository.salvar(admin);
        repository.salvar(bia);
        repository.salvar(ana);
        repository.salvar(caio);
        sincronizar();

        assertThat(repository.listarPorSituacao(Situacao.PENDENTE))
                .extracting(Usuario::getNome)
                .containsExactly("Ana", "Bia");
        assertThat(repository.listarPorSituacao(Situacao.APROVADO))
                .extracting(Usuario::getNome)
                .containsExactly("Administrador", "Caio");
        assertThat(repository.listarPorSituacao(Situacao.BLOQUEADO)).isEmpty();
    }

    private long contarUsuarios() {
        return em.getEntityManager()
                .createQuery("select count(u) from UsuarioEntity u", Long.class)
                .getSingleResult();
    }
}
