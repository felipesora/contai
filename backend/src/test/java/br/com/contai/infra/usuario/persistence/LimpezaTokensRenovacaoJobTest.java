package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Duration;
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
 * O DELETE do job contra o Postgres do Testcontainers. O job é criado à mão, com um relógio fixo, e roda na
 * transação do teste.
 *
 * <p>Linha do tempo: a família antiga nasce em T0 e morre em T0 + 30 dias; a recente nasce em T0 + 20 dias.
 * O job roda em T0 + 31 dias.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class, TokenRenovacaoRepositoryAdapter.class})
class LimpezaTokensRenovacaoJobTest {

    private static final Instant T0 = Instant.parse("2026-01-01T08:00:00Z");

    @Autowired
    TokenRenovacaoRepository repository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TokenRenovacaoJpaRepository jpa;

    @Autowired
    TestEntityManager em;

    private Usuario ana;
    private Usuario bia;

    private static Clock em(Instant instante) {
        return Clock.fixed(instante, ZoneOffset.UTC);
    }

    private static Instant dias(int n) {
        return T0.plus(Duration.ofDays(n));
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    private void rodarJobEm(Instant quando) {
        new LimpezaTokensRenovacaoJob(jpa, em(quando)).apagarFamiliasExpiradas();
        sincronizar();
    }

    private boolean existe(String valorCookie) {
        return repository.buscarPorHash(TokenRenovacao.hashDe(valorCookie)).isPresent();
    }

    /**
     * Login em 'quando' e duas renovações, um minuto depois cada: R1 → R2 → R3 ligados por substituido_por.
     *
     * <p>Grava na mesma ordem da aplicação: o token existe no banco antes de ser rotacionado, e cada
     * rotação grava o novo (INSERT) e o antigo (UPDATE) juntos. Montar a corrente inteira em memória e
     * salvar tudo de uma vez seriam três INSERTs, e o de R1 apontaria para um R2 que ainda não existe.
     */
    private void familiaComRotacoes(Usuario usuario, String prefixo, Instant quando) {
        TokenRenovacao r1 =
                TokenRenovacao.emitirNoLogin(usuario.getId(), TokenRenovacao.hashDe(prefixo + "-1"), em(quando));
        repository.salvar(r1);
        em.flush();

        TokenRenovacao r2 = r1.rotacionar(TokenRenovacao.hashDe(prefixo + "-2"), em(quando.plusSeconds(60)));
        repository.salvar(r1);
        repository.salvar(r2);
        em.flush();

        TokenRenovacao r3 = r2.rotacionar(TokenRenovacao.hashDe(prefixo + "-3"), em(quando.plusSeconds(120)));
        repository.salvar(r2);
        repository.salvar(r3);
        em.flush();
    }

    @BeforeEach
    void criarUsuarios() {
        ana = Usuario.cadastrar("Ana", "ana@exemplo.com", "{bcrypt}a", em(T0));
        bia = Usuario.cadastrar("Bia", "bia@exemplo.com", "{bcrypt}b", em(T0));
        usuarioRepository.salvar(ana);
        usuarioRepository.salvar(bia);
        sincronizar();
    }

    @Test
    void apagaAFamiliaVencidaInteiraMesmoComACorrenteDeSubstituicoes() {
        // Se apagasse token por token, a FK substituido_por recusaria o DELETE
        familiaComRotacoes(ana, "antiga", T0);
        sincronizar();

        rodarJobEm(dias(31));

        assertThat(existe("antiga-1")).isFalse();
        assertThat(existe("antiga-2")).isFalse();
        assertThat(existe("antiga-3")).isFalse();
    }

    @Test
    void mantemAFamiliaDentroDos30DiasMesmoComTokensInativosHaMaisDe7Dias() {
        // A família recente nasceu no dia 20: o expira_em (dia 27) já passou no dia 31, mas a família vale
        // até o dia 50. Os tokens ficam: o antigo ainda serve para detectar reuso.
        familiaComRotacoes(ana, "recente", dias(20));
        sincronizar();

        rodarJobEm(dias(31));

        assertThat(existe("recente-1")).isTrue();
        assertThat(existe("recente-2")).isTrue();
        assertThat(existe("recente-3")).isTrue();
    }

    @Test
    void soApagaAsFamiliasVencidasDeTodosOsUsuarios() {
        familiaComRotacoes(ana, "ana-antiga", T0);
        familiaComRotacoes(ana, "ana-recente", dias(20));
        // Meio dia depois do T0: vence no dia 30 às 20h, antes do job. Nascer no dia 1 venceria no dia 31,
        // o instante exato em que o job roda, e o limite exato não é apagado (veja o teste abaixo).
        familiaComRotacoes(bia, "bia-antiga", T0.plus(Duration.ofHours(12)));
        sincronizar();

        rodarJobEm(dias(31));

        assertThat(existe("ana-antiga-3")).isFalse();
        assertThat(existe("bia-antiga-3")).isFalse();
        assertThat(existe("ana-recente-3")).isTrue();
        assertThat(contarTokens()).isEqualTo(3);
    }

    @Test
    void noInstanteExatoDoLimiteAFamiliaAindaNaoEApagada() {
        // familia_expira_em < agora: no limite exato o avaliarUso já diz EXPIRADO, mas apagar fica para o
        // dia seguinte. Um dia a mais na tabela não faz diferença.
        familiaComRotacoes(ana, "limite", T0);
        sincronizar();

        rodarJobEm(dias(30));

        assertThat(existe("limite-1")).isTrue();
    }

    @Test
    void semNadaVencidoNaoApagaNada() {
        familiaComRotacoes(ana, "nova", dias(30));
        sincronizar();

        rodarJobEm(dias(31));

        assertThat(contarTokens()).isEqualTo(3);
    }

    private long contarTokens() {
        return em.getEntityManager()
                .createQuery("select count(t) from TokenRenovacaoEntity t", Long.class)
                .getSingleResult();
    }
}
