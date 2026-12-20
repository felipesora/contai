package br.com.contai.infra.recorrencia.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.CriarContaUseCase;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.OcorrenciasDoUsuario;
import br.com.contai.application.recorrencia.usecase.RecorrenciasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.categoria.persistence.CategoriaRepositoryAdapter;
import br.com.contai.infra.conta.persistence.ContaRepositoryAdapter;
import br.com.contai.infra.lancamento.persistence.LancamentoRepositoryAdapter;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dois toques rápidos em "Recebi" (issue #154), no modelo do {@code TokenRenovacaoRepositoryAdapterSemTransacaoTest}:
 * sem a transação desfeita do DataJpaTest (NOT_SUPPORTED na classe), cada toque abre a própria transação e roda o
 * {@link ConfirmarPrevistoUseCase} de verdade, com os adapters do banco. O que é gravado é confirmado no banco; o
 * {@link #limpar()} apaga tudo no fim.
 *
 * <p>Sem a trava, a UNIQUE (recorrencia_id, mes_referencia) da V5 já impediria dois lançamentos, mas o segundo toque
 * receberia um erro do banco (500). Com a trava, ele espera o primeiro terminar e recebe 422.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({
    TestcontainersConfiguration.class,
    UsuarioRepositoryAdapter.class,
    ContaRepositoryAdapter.class,
    CategoriaRepositoryAdapter.class,
    LancamentoRepositoryAdapter.class,
    RecorrenciaRepositoryAdapter.class,
    OcorrenciaRepositoryAdapter.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ConfirmarPrevistoSemTransacaoTest {

    private static final long ESPERA_MAXIMA_SEGUNDOS = 10; // se a trava nunca soltar, o teste falha em vez de travar

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    ContaRepository contaRepository;

    @Autowired
    CategoriaRepository categoriaRepository;

    @Autowired
    LancamentoRepository lancamentoRepository;

    @Autowired
    RecorrenciaRepository recorrenciaRepository;

    @Autowired
    OcorrenciaRepository ocorrenciaRepository;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    JdbcTemplate jdbc;

    private final Clock clock = Clock.systemUTC();
    private final Calendario calendario = new Calendario(clock);
    private TransactionTemplate transacao;
    private ExecutorService toques;
    private UUID ana;
    private UUID conta;
    private UUID salario;
    private ConfirmarPrevistoUseCase confirmar;

    @BeforeEach
    void salarioConfirmadoNoBanco() {
        transacao = new TransactionTemplate(transactionManager);
        toques = Executors.newFixedThreadPool(2);
        Usuario usuario = Usuario.cadastrar("Ana", "ana-" + UUID.randomUUID() + "@exemplo.com", "{bcrypt}a", clock);
        ana = usuario.getId();
        CurrentUser logada = () -> ana;
        ContasDoUsuario contas = new ContasDoUsuario(contaRepository, lancamentoRepository, logada);

        transacao.executeWithoutResult(status -> {
            usuarioRepository.salvar(usuario);
            conta = new CriarContaUseCase(contaRepository, lancamentoRepository, logada, calendario, clock)
                    .executar("Nubank", TipoConta.CORRENTE, null, null, new BigDecimal("100.00"))
                    .id();
            Recorrencia r = Recorrencia.reconstituir(
                    UUID.randomUUID(),
                    ana,
                    conta,
                    null,
                    null,
                    "Salário",
                    TipoMovimento.RECEITA,
                    new BigDecimal("4000.00"),
                    Frequencia.MENSAL,
                    null,
                    RegraDeData.diaUtil(5),
                    mesAtual(),
                    null,
                    Instant.now(clock));
            recorrenciaRepository.salvar(r);
            salario = r.getId();
        });

        RecorrenciasDoUsuario recorrencias = new RecorrenciasDoUsuario(recorrenciaRepository, logada, calendario);
        confirmar = new ConfirmarPrevistoUseCase(
                new OcorrenciasDoUsuario(recorrencias, ocorrenciaRepository, clock),
                contas,
                new CategoriasDoUsuario(categoriaRepository, logada),
                lancamentoRepository,
                ocorrenciaRepository,
                new RecalculadorSaldoInicial(lancamentoRepository),
                calendario,
                clock);
    }

    @AfterEach
    void limpar() {
        toques.shutdownNow();
        for (String tabela : List.of("recorrencia_ocorrencia", "recorrencia", "lancamento", "conta", "categoria")) {
            jdbc.update("DELETE FROM " + tabela + " WHERE user_id = ?", ana);
        }
        jdbc.update("DELETE FROM usuario WHERE id = ?", ana);
    }

    private YearMonth mesAtual() {
        return YearMonth.from(calendario.hoje());
    }

    /**
     * Um toque em "Recebi": o caso de uso numa transação só, como o proxy do Spring faria. Devolve o erro, se houve.
     */
    private Optional<RuntimeException> tocar(CyclicBarrier largada) {
        aguardar(largada);
        try {
            transacao.executeWithoutResult(status -> confirmar.executar(
                    salario, mesAtual(), new BigDecimal("4000.00"), calendario.hoje(), conta, false));
            return Optional.empty();
        } catch (RuntimeException e) {
            return Optional.of(e);
        }
    }

    @RepeatedTest(5)
    void deDuasConfirmacoesAoMesmoTempoSoUmaVence() throws Exception {
        // Os dois toques partem juntos (barreira); quem trava primeiro varia a cada repetição
        CyclicBarrier largada = new CyclicBarrier(2);

        CompletableFuture<Optional<RuntimeException>> primeiro =
                CompletableFuture.supplyAsync(() -> tocar(largada), toques);
        CompletableFuture<Optional<RuntimeException>> segundo =
                CompletableFuture.supplyAsync(() -> tocar(largada), toques);
        List<RuntimeException> erros = Stream.of(
                        primeiro.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS),
                        segundo.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS))
                .flatMap(Optional::stream)
                .toList();

        // Um vence; o outro recebe a regra de negócio (422), e não o erro da UNIQUE do banco (500)
        assertThat(erros)
                .singleElement()
                .isInstanceOf(RegraDeNegocioException.class)
                .hasFieldOrPropertyWithValue("message", "Este mês já foi confirmado.");
        assertThat(receitasDaConta()).isEqualTo(1);
        assertThat(saldo()).isEqualByComparingTo("4100.00");
    }

    @Test
    void buscarPorIdTravandoForaDeTransacaoEErro() {
        // Fora de transação a trava seria solta logo depois do SELECT: melhor falhar do que não proteger
        assertThatThrownBy(() -> recorrenciaRepository.buscarPorIdTravando(salario, ana))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private int receitasDaConta() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM lancamento WHERE conta_id = ? AND tipo = 'RECEITA'", Integer.class, conta);
    }

    private BigDecimal saldo() {
        return jdbc.queryForObject("SELECT sum(valor) FROM lancamento WHERE conta_id = ?", BigDecimal.class, conta);
    }

    private static void aguardar(CyclicBarrier barreira) {
        try {
            barreira.await(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
