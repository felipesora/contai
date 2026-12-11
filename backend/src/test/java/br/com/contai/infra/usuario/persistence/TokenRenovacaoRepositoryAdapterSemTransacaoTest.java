package br.com.contai.infra.usuario.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.usuario.model.ResultadoUsoToken;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Testes que não podem rodar dentro da transação desfeita do DataJpaTest (NOT_SUPPORTED na classe): cada
 * um abre as próprias transações com TransactionTemplate, como os casos de uso vão fazer.
 *
 * <p>O que é gravado aqui é confirmado de verdade no banco; o {@link #limpar()} apaga tudo no fim.
 *
 * <p>Critério de pronto da issue #61: de dois refreshes simultâneos com o mesmo token, só um vence.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class, TokenRenovacaoRepositoryAdapter.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TokenRenovacaoRepositoryAdapterSemTransacaoTest {

    private static final String COOKIE = "cookie-das-duas-abas";
    private static final long ESPERA_MAXIMA_SEGUNDOS = 10; // se o lock nunca soltar, o teste falha em vez de travar

    @Autowired
    TokenRenovacaoRepository repository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TokenRenovacaoJpaRepository tokenJpa;

    @Autowired
    UsuarioJpaRepository usuarioJpa;

    @Autowired
    PlatformTransactionManager transactionManager;

    private TransactionTemplate transacao;
    private ExecutorService abas;
    private TokenRenovacao tokenDoLogin;

    @BeforeEach
    void loginConfirmadoNoBanco() {
        transacao = new TransactionTemplate(transactionManager);
        abas = Executors.newFixedThreadPool(2);
        transacao.executeWithoutResult(status -> {
            Usuario ana = Usuario.cadastrar("Ana", "ana@exemplo.com", "{bcrypt}a", Clock.systemUTC());
            usuarioRepository.salvar(ana);
            tokenDoLogin = TokenRenovacao.emitirNoLogin(ana.getId(), TokenRenovacao.hashDe(COOKIE), Clock.systemUTC());
            repository.salvar(tokenDoLogin);
        });
    }

    @AfterEach
    void limpar() {
        abas.shutdownNow();
        transacao.executeWithoutResult(status -> {
            tokenJpa.deleteAllInBatch(); // um DELETE só: a FK substituido_por não atrapalha
            usuarioJpa.deleteAllInBatch();
        });
    }

    /** Resultado de uma aba: o que o avaliarUso disse e, se venceu, o token novo. */
    private record Tentativa(ResultadoUsoToken resultado, TokenRenovacao novo) {}

    /**
     * O que o RenovarSessaoUseCase faz com o token, numa transação: buscar travando, avaliar e, se válido,
     * rotacionar e salvar os dois. 'depoisDeTravar' roda com a linha já travada, antes do commit.
     */
    private Tentativa renovar(String novoCookie, Runnable depoisDeTravar) {
        return transacao.execute(status -> {
            TokenRenovacao atual = repository
                    .buscarPorHashParaRenovar(TokenRenovacao.hashDe(COOKIE))
                    .orElseThrow();
            depoisDeTravar.run();
            ResultadoUsoToken resultado = atual.avaliarUso(Clock.systemUTC());
            if (resultado != ResultadoUsoToken.VALIDO) {
                return new Tentativa(resultado, null);
            }
            TokenRenovacao novo = atual.rotacionar(TokenRenovacao.hashDe(novoCookie), Clock.systemUTC());
            repository.salvar(atual);
            repository.salvar(novo);
            return new Tentativa(resultado, novo);
        });
    }

    private List<TokenRenovacao> tokensVivosDaFamilia() {
        return tokenJpa.findAll().stream()
                .map(TokenRenovacaoEntity::paraDominio)
                .filter(t -> t.getFamiliaId().equals(tokenDoLogin.getFamiliaId()))
                .filter(t -> t.getRevogadoEm() == null)
                .toList();
    }

    @Test
    void aSegundaAbaEsperaAPrimeiraTerminarEPerde() throws Exception {
        // Ordem forçada: a aba 1 trava o token e segura a transação aberta; só então a aba 2 tenta.
        CountDownLatch aba1Travou = new CountDownLatch(1);
        CountDownLatch liberarAba1 = new CountDownLatch(1);

        CompletableFuture<Tentativa> aba1 = CompletableFuture.supplyAsync(
                () -> renovar("cookie-aba-1", () -> {
                    aba1Travou.countDown();
                    aguardar(liberarAba1);
                }),
                abas);
        assertThat(aba1Travou.await(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS)).isTrue();

        CompletableFuture<Tentativa> aba2 =
                CompletableFuture.supplyAsync(() -> renovar("cookie-aba-2", () -> {}), abas);

        // O SELECT ... FOR UPDATE da aba 2 fica parado no banco enquanto a aba 1 não confirma.
        // Sem o lock, a aba 2 leria o token ainda válido e terminaria aqui mesmo, também vencendo.
        Thread.sleep(500);
        assertThat(aba2).as("a aba 2 deveria estar esperando o lock da aba 1").isNotDone();

        liberarAba1.countDown();
        Tentativa primeira = aba1.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS);
        Tentativa segunda = aba2.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS);

        assertThat(primeira.resultado()).isEqualTo(ResultadoUsoToken.VALIDO);
        // A aba 2 vê o token trocado há milissegundos: é outra aba, não um ladrão. Só 401, sem revogar nada.
        assertThat(segunda.resultado()).isEqualTo(ResultadoUsoToken.REUSO_TOLERADO);
        assertThat(tokensVivosDaFamilia())
                .singleElement()
                .extracting(TokenRenovacao::getId)
                .isEqualTo(primeira.novo().getId());
    }

    @RepeatedTest(5)
    void deDoisRefreshesAoMesmoTempoSoUmVence() throws Exception {
        // As duas abas partem juntas (barreira); quem trava primeiro varia a cada repetição.
        CyclicBarrier largada = new CyclicBarrier(2);

        CompletableFuture<Tentativa> aba1 = CompletableFuture.supplyAsync(
                () -> {
                    aguardar(largada);
                    return renovar("cookie-aba-1", () -> {});
                },
                abas);
        CompletableFuture<Tentativa> aba2 = CompletableFuture.supplyAsync(
                () -> {
                    aguardar(largada);
                    return renovar("cookie-aba-2", () -> {});
                },
                abas);

        List<ResultadoUsoToken> resultados = List.of(
                aba1.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS).resultado(),
                aba2.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS).resultado());

        assertThat(resultados).containsExactlyInAnyOrder(ResultadoUsoToken.VALIDO, ResultadoUsoToken.REUSO_TOLERADO);
        // A família continua com um único token vivo: a detecção de roubo segue funcionando
        assertThat(tokensVivosDaFamilia()).hasSize(1);
    }

    @Test
    void buscarPorHashParaRenovarForaDeTransacaoEErro() {
        // Fora de transação a trava seria solta logo depois do SELECT: melhor falhar do que não proteger
        assertThatThrownBy(() -> repository.buscarPorHashParaRenovar(TokenRenovacao.hashDe(COOKIE)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private static void aguardar(CountDownLatch latch) {
        try {
            if (!latch.await(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Tempo esgotado esperando o teste liberar a aba");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void aguardar(CyclicBarrier barreira) {
        try {
            barreira.await(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
