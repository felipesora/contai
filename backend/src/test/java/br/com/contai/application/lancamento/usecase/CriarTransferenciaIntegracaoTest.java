package br.com.contai.application.lancamento.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.CriarContaUseCase;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.conta.persistence.ContaRepositoryAdapter;
import br.com.contai.infra.lancamento.persistence.LancamentoRepositoryAdapter;
import br.com.contai.infra.shared.config.RelogioConfig;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pronto quando da #86: uma transferência que falha no meio não deixa linha sozinha. Roda fora da transação do
 * teste (NOT_SUPPORTED) para valer a transação do próprio caso de uso, que é confirmada ou desfeita de verdade.
 * A falha é forçada ao gravar a segunda linha, depois de a primeira já ter ido para o banco.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({
    TestcontainersConfiguration.class,
    RelogioConfig.class,
    Calendario.class,
    UsuarioRepositoryAdapter.class,
    ContaRepositoryAdapter.class,
    LancamentoRepositoryAdapter.class,
    ContasDoUsuario.class,
    RecalculadorSaldoInicial.class,
    LancamentosDoUsuario.class,
    CriarContaUseCase.class,
    CriarTransferenciaUseCase.class,
    CriarTransferenciaIntegracaoTest.Config.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CriarTransferenciaIntegracaoTest {

    @Autowired
    CriarContaUseCase criarConta;

    @Autowired
    Calendario calendario;

    @Autowired
    CriarTransferenciaUseCase criarTransferencia;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    LancamentoRepository lancamentoRepository;

    @Autowired
    UsuarioLogado usuarioLogado;

    @Autowired
    FalhaNaSegundaLinha falha;

    @Autowired
    PlatformTransactionManager transactionManager;

    @PersistenceContext
    EntityManager em;

    private TransactionTemplate transacao;
    private UUID nubank;
    private UUID inter;
    private LocalDate hoje;

    @BeforeEach
    void contasConfirmadasNoBanco() {
        // O bean é o mesmo em todos os testes da classe: a falha ligada num teste não pode vazar para o próximo
        falha.ligada = false;
        falha.linhasGravadasAntesDaFalha = 0;
        transacao = new TransactionTemplate(transactionManager);
        transacao.executeWithoutResult(status -> {
            Usuario ana = Usuario.cadastrar("Ana", "ana@exemplo.com", "{bcrypt}a", Clock.systemUTC());
            usuarioRepository.salvar(ana);
            usuarioLogado.id = ana.getId();
        });
        nubank = criarConta
                .executar("Nubank", TipoConta.CORRENTE, null, null, new BigDecimal("1000.00"))
                .id();
        inter = criarConta
                .executar("Inter", TipoConta.CORRENTE, null, null, new BigDecimal("0.00"))
                .id();
        // Saldos informados três dias atrás: a transferência de hoje fica depois da referência e muda os saldos
        hoje = calendario.hoje();
        transacao.executeWithoutResult(status -> {
            em.createNativeQuery("update conta set data_referencia = ?1")
                    .setParameter(1, hoje.minusDays(3))
                    .executeUpdate();
            em.createNativeQuery("update lancamento set data = ?1 where tipo = 'SALDO_INICIAL'")
                    .setParameter(1, hoje.minusDays(3))
                    .executeUpdate();
        });
    }

    @AfterEach
    void limpar() {
        transacao.executeWithoutResult(status -> {
            em.createNativeQuery("delete from lancamento").executeUpdate();
            em.createNativeQuery("delete from conta").executeUpdate();
            em.createNativeQuery("delete from usuario").executeUpdate();
        });
    }

    @Test
    void semFalhaGravaAsDuasLinhas() {
        criarTransferencia.executar(nubank, inter, new BigDecimal("300.00"), hoje, "Reserva", false, false);

        assertThat(linhasDeTransferencia()).isEqualTo(2);
        assertThat(saldos())
                .containsEntry(nubank, new BigDecimal("700.00"))
                .containsEntry(inter, new BigDecimal("300.00"));
    }

    @Test
    void falhaAoGravarASegundaLinhaDesfazAPrimeira() {
        falha.ligada = true;

        assertThatThrownBy(() -> criarTransferencia.executar(
                        nubank, inter, new BigDecimal("300.00"), hoje, "Reserva", false, false))
                .hasMessage(FalhaNaSegundaLinha.MENSAGEM);

        assertThat(falha.linhasGravadasAntesDaFalha).isEqualTo(1);
        assertThat(linhasDeTransferencia()).isZero();
        assertThat(saldos())
                .containsEntry(nubank, new BigDecimal("1000.00"))
                .containsEntry(inter, new BigDecimal("0.00"));
    }

    private long linhasDeTransferencia() {
        return transacao.execute(
                status -> ((Number) em.createNativeQuery("select count(*) from lancamento where tipo = 'TRANSFERENCIA'")
                                .getSingleResult())
                        .longValue());
    }

    private Map<UUID, BigDecimal> saldos() {
        return transacao.execute(
                status -> lancamentoRepository.calcularSaldos(List.of(nubank, inter), usuarioLogado.id));
    }

    static class UsuarioLogado implements CurrentUser {

        UUID id;

        @Override
        public UUID id() {
            return id;
        }
    }

    /**
     * Repositório real com uma falha opcional: quando ligada, grava a primeira linha de transferência e lança
     * erro na segunda, como uma queda de conexão no meio do caso de uso.
     */
    static class FalhaNaSegundaLinha implements LancamentoRepository {

        static final String MENSAGEM = "Falha simulada ao gravar a segunda linha";

        private final LancamentoRepository real;
        boolean ligada;
        int linhasGravadasAntesDaFalha;

        FalhaNaSegundaLinha(LancamentoRepository real) {
            this.real = real;
        }

        @Override
        public void salvar(Lancamento lancamento) {
            if (ligada && lancamento.getTipo() == TipoLancamento.TRANSFERENCIA) {
                if (linhasGravadasAntesDaFalha == 1) {
                    throw new IllegalStateException(MENSAGEM);
                }
                real.salvar(lancamento);
                // A consulta obriga o Hibernate a mandar o INSERT da primeira linha antes da falha
                real.listarPorTransferencia(lancamento.getTransferenciaId(), lancamento.getUserId());
                linhasGravadasAntesDaFalha++;
                return;
            }
            real.salvar(lancamento);
        }

        @Override
        public Optional<Lancamento> buscarPorId(UUID id, UUID userId) {
            return real.buscarPorId(id, userId);
        }

        @Override
        public List<Lancamento> listarPorConta(UUID contaId, UUID userId) {
            return real.listarPorConta(contaId, userId);
        }

        @Override
        public List<Lancamento> listarPorContas(Collection<UUID> contaIds, UUID userId) {
            return real.listarPorContas(contaIds, userId);
        }

        @Override
        public List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId) {
            return real.listarPorContaEPeriodo(contaId, inicio, fim, userId);
        }

        @Override
        public List<Lancamento> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId) {
            return real.listarPorPeriodo(inicio, fim, userId);
        }

        @Override
        public List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId) {
            return real.listarPorTransferencia(transferenciaId, userId);
        }

        @Override
        public List<OutraConta> buscarOutrasContas(Collection<UUID> transferenciaIds, UUID contaId, UUID userId) {
            return real.buscarOutrasContas(transferenciaIds, contaId, userId);
        }

        @Override
        public Map<UUID, BigDecimal> calcularSaldos(Collection<UUID> contaIds, UUID userId) {
            return real.calcularSaldos(contaIds, userId);
        }

        @Override
        public boolean existeAlemDoSaldoInicial(UUID contaId, UUID userId) {
            return real.existeAlemDoSaldoInicial(contaId, userId);
        }

        @Override
        public List<TotalPorCategoria> somarPorCategoria(LocalDate inicio, LocalDate fim, UUID userId) {
            return real.somarPorCategoria(inicio, fim, userId);
        }

        @Override
        public List<TotalPorMes> somarPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
            return real.somarPorMes(inicio, fim, userId);
        }

        @Override
        public List<EntradasPorMes> somarEntradasDeTransferenciaPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
            return real.somarEntradasDeTransferenciaPorMes(inicio, fim, userId);
        }

        @Override
        public boolean existePorCategoria(UUID categoriaId, UUID userId) {
            return real.existePorCategoria(categoriaId, userId);
        }

        @Override
        public void excluir(Lancamento lancamento) {
            real.excluir(lancamento);
        }

        @Override
        public void excluirPorConta(UUID contaId, UUID userId) {
            real.excluirPorConta(contaId, userId);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Config {

        @Bean
        UsuarioLogado usuarioLogado() {
            return new UsuarioLogado();
        }

        @Bean
        @Primary
        FalhaNaSegundaLinha falhaNaSegundaLinha(LancamentoRepositoryAdapter real) {
            return new FalhaNaSegundaLinha(real);
        }
    }
}
