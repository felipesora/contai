package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * TokenRenovacaoRepositoryAdapter contra o Postgres do Testcontainers. O teste de dois refreshes ao mesmo
 * tempo (o lock de verdade, com duas transações) fica em TokenRenovacaoRepositoryAdapterSemTransacaoTest,
 * porque precisa de transações próprias em vez da transação desfeita de cada teste.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class, TokenRenovacaoRepositoryAdapter.class})
class TokenRenovacaoRepositoryAdapterTest {

    private static final Instant T0 = Instant.parse("2026-01-01T08:00:00Z");
    private static final Instant UM_MINUTO_DEPOIS = T0.plusSeconds(60);
    private static final Instant UMA_HORA_DEPOIS = T0.plusSeconds(3600);

    @Autowired
    TokenRenovacaoRepository repository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TestEntityManager em;

    // user_id é chave estrangeira: os tokens precisam de usuários de verdade
    private Usuario ana;
    private Usuario bia;

    private static Clock em(Instant instante) {
        return Clock.fixed(instante, ZoneOffset.UTC);
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @BeforeEach
    void criarUsuarios() {
        ana = Usuario.cadastrar("Ana", "ana@exemplo.com", "{bcrypt}a", em(T0));
        bia = Usuario.cadastrar("Bia", "bia@exemplo.com", "{bcrypt}b", em(T0));
        usuarioRepository.salvar(ana);
        usuarioRepository.salvar(bia);
        sincronizar();
    }

    private TokenRenovacao loginDe(Usuario usuario, String valorCookie) {
        TokenRenovacao token =
                TokenRenovacao.emitirNoLogin(usuario.getId(), TokenRenovacao.hashDe(valorCookie), em(T0));
        repository.salvar(token);
        return token;
    }

    private TokenRenovacao buscar(String valorCookie) {
        return repository.buscarPorHash(TokenRenovacao.hashDe(valorCookie)).orElseThrow();
    }

    @Test
    void salvarCriaEBuscarPorHashDevolveTodosOsCampos() {
        TokenRenovacao token = loginDe(ana, "cookie-1");
        sincronizar();

        assertThat(buscar("cookie-1")).usingRecursiveComparison().isEqualTo(token);
    }

    @Test
    void buscarPorHashInexistenteDevolveVazio() {
        assertThat(repository.buscarPorHash(TokenRenovacao.hashDe("nunca-emitido")))
                .isEmpty();
        assertThat(repository.buscarPorHashParaRenovar(TokenRenovacao.hashDe("nunca-emitido")))
                .isEmpty();
    }

    @Test
    void buscarPorHashParaRenovarEncontraDentroDaTransacao() {
        TokenRenovacao token = loginDe(ana, "cookie-1");
        sincronizar();

        assertThat(repository.buscarPorHashParaRenovar(TokenRenovacao.hashDe("cookie-1")))
                .get()
                .usingRecursiveComparison()
                .isEqualTo(token);
    }

    @Test
    void rotacaoGravaOTokenAtualRevogadoEONovoNaMesmaFamilia() {
        // O caminho do RenovarSessaoUseCase: buscar travando, rotacionar, salvar os dois.
        // substituido_por é chave estrangeira para o token novo, que ainda não existe quando o atual é salvo:
        // funciona porque o Hibernate grava os INSERTs antes dos UPDATEs no flush.
        loginDe(ana, "cookie-1");
        sincronizar();

        TokenRenovacao atual = repository
                .buscarPorHashParaRenovar(TokenRenovacao.hashDe("cookie-1"))
                .orElseThrow();
        TokenRenovacao novo = atual.rotacionar(TokenRenovacao.hashDe("cookie-2"), em(UM_MINUTO_DEPOIS));
        repository.salvar(atual);
        repository.salvar(novo);
        sincronizar();

        TokenRenovacao antigo = buscar("cookie-1");
        assertThat(antigo.getRevogadoEm()).isEqualTo(UM_MINUTO_DEPOIS);
        assertThat(antigo.getSubstituidoPor()).isEqualTo(novo.getId());

        TokenRenovacao vigente = buscar("cookie-2");
        assertThat(vigente).usingRecursiveComparison().isEqualTo(novo);
        assertThat(vigente.getFamiliaId()).isEqualTo(antigo.getFamiliaId());
        assertThat(vigente.getRevogadoEm()).isNull();
    }

    @Test
    void revogarFamiliaPreservaORevogadoEmOriginalENaoMexeEmOutraFamilia() {
        // Família 1: cookie-1 já foi substituído por cookie-2 há uma hora
        TokenRenovacao primeiro = loginDe(ana, "cookie-1");
        TokenRenovacao segundo = primeiro.rotacionar(TokenRenovacao.hashDe("cookie-2"), em(UM_MINUTO_DEPOIS));
        repository.salvar(primeiro);
        repository.salvar(segundo);
        // Família 2: outro login da Ana (outro dispositivo)
        loginDe(ana, "outro-dispositivo");
        sincronizar();

        repository.revogarFamilia(primeiro.getFamiliaId(), UMA_HORA_DEPOIS);
        sincronizar();

        // a tolerância de 30 s conta a partir do revogadoEm original: ele não pode ser sobrescrito
        assertThat(buscar("cookie-1").getRevogadoEm()).isEqualTo(UM_MINUTO_DEPOIS);
        assertThat(buscar("cookie-2").getRevogadoEm()).isEqualTo(UMA_HORA_DEPOIS);
        assertThat(buscar("outro-dispositivo").getRevogadoEm()).isNull();
    }

    @Test
    void revogarTodosDoUsuarioRevogaTodasAsFamiliasDeleESoDele() {
        TokenRenovacao primeiro = loginDe(ana, "ana-notebook");
        TokenRenovacao segundo = primeiro.rotacionar(TokenRenovacao.hashDe("ana-notebook-2"), em(UM_MINUTO_DEPOIS));
        repository.salvar(primeiro);
        repository.salvar(segundo);
        loginDe(ana, "ana-celular");
        loginDe(bia, "bia-celular");
        sincronizar();

        repository.revogarTodosDoUsuario(ana.getId(), UMA_HORA_DEPOIS);
        sincronizar();

        assertThat(buscar("ana-notebook").getRevogadoEm()).isEqualTo(UM_MINUTO_DEPOIS);
        assertThat(buscar("ana-notebook-2").getRevogadoEm()).isEqualTo(UMA_HORA_DEPOIS);
        assertThat(buscar("ana-celular").getRevogadoEm()).isEqualTo(UMA_HORA_DEPOIS);
        assertThat(buscar("bia-celular").getRevogadoEm()).isNull();
    }

    @Test
    void revogarIncluiOTokenQueAindaEstavaSoEmMemoria() {
        // Sem sincronizar: o token ainda não foi gravado quando o UPDATE roda (flushAutomatically)
        loginDe(ana, "cookie-1");

        repository.revogarTodosDoUsuario(ana.getId(), UMA_HORA_DEPOIS);
        sincronizar();

        assertThat(buscar("cookie-1").getRevogadoEm()).isEqualTo(UMA_HORA_DEPOIS);
    }

    @Test
    void depoisDeRevogarABuscaNaMesmaTransacaoJaVeORevogado() {
        // Carrega o token (fica no cache do Hibernate) e revoga com UPDATE direto no banco. Sem
        // clearAutomatically, a segunda busca devolveria a cópia do cache, ainda sem revogadoEm.
        TokenRenovacao token = loginDe(ana, "cookie-1");
        sincronizar();
        buscar("cookie-1");

        repository.revogarFamilia(token.getFamiliaId(), UMA_HORA_DEPOIS);

        assertThat(buscar("cookie-1").getRevogadoEm()).isEqualTo(UMA_HORA_DEPOIS);
    }
}
