package br.com.contai.infra.recorrencia.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.conta.persistence.ContaRepositoryAdapter;
import br.com.contai.infra.lancamento.persistence.LancamentoRepositoryAdapter;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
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
@Import({
    TestcontainersConfiguration.class,
    UsuarioRepositoryAdapter.class,
    ContaRepositoryAdapter.class,
    LancamentoRepositoryAdapter.class,
    RecorrenciaRepositoryAdapter.class,
    OcorrenciaRepositoryAdapter.class
})
class OcorrenciaRepositoryAdapterTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);

    @Autowired
    OcorrenciaRepository repository;

    @Autowired
    RecorrenciaRepository recorrenciaRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    ContaRepository contaRepository;

    @Autowired
    LancamentoRepository lancamentoRepository;

    @Autowired
    TestEntityManager em;

    private UUID ana;
    private UUID bia;
    private UUID salarioDaAna;
    private UUID salarioDaBia;

    @BeforeEach
    void criarRecorrencias() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
        salarioDaAna = salario(ana);
        salarioDaBia = salario(bia);
    }

    @Test
    void salvaEDevolveTodosOsCampos() {
        Ocorrencia nova = Ocorrencia.nova(ana, salarioDaAna, JANEIRO, clock);
        nova.ajustarData(LocalDate.of(2027, 1, 11));
        repository.salvar(nova);
        sincronizar();

        Ocorrencia lida = repository.buscar(salarioDaAna, JANEIRO, ana).orElseThrow();

        assertThat(lida.getId()).isEqualTo(nova.getId());
        assertThat(lida.getUserId()).isEqualTo(ana);
        assertThat(lida.getRecorrenciaId()).isEqualTo(salarioDaAna);
        assertThat(lida.getMesReferencia()).isEqualTo(JANEIRO);
        assertThat(lida.getLancamentoId()).isNull();
        assertThat(lida.isPulada()).isFalse();
        assertThat(lida.getDataAjustada()).isEqualTo(LocalDate.of(2027, 1, 11));
        assertThat(lida.getCriadoEm()).isEqualTo(Instant.now(clock));
    }

    @Test
    void salvarDeNovoAtualizaAMesmaLinha() {
        Ocorrencia nova = Ocorrencia.nova(ana, salarioDaAna, JANEIRO, clock);
        repository.salvar(nova);
        sincronizar();

        Ocorrencia lida = repository.buscar(salarioDaAna, JANEIRO, ana).orElseThrow();
        lida.pular();
        repository.salvar(lida);
        sincronizar();

        assertThat(repository.listarPorUsuario(ana)).singleElement().satisfies(o -> {
            assertThat(o.getId()).isEqualTo(nova.getId());
            assertThat(o.isPulada()).isTrue();
        });
    }

    @Test
    void buscaPeloMesDeReferencia() {
        repository.salvar(Ocorrencia.nova(ana, salarioDaAna, JANEIRO, clock));
        sincronizar();

        assertThat(repository.buscar(salarioDaAna, JANEIRO.plusMonths(1), ana)).isEmpty();
    }

    @Test
    void naoDevolveOcorrenciaDeOutroUsuario() {
        repository.salvar(Ocorrencia.nova(ana, salarioDaAna, JANEIRO, clock));
        repository.salvar(Ocorrencia.nova(bia, salarioDaBia, JANEIRO, clock));
        sincronizar();

        assertThat(repository.buscar(salarioDaAna, JANEIRO, bia)).isEmpty();
        assertThat(repository.listarPorUsuario(ana))
                .extracting(Ocorrencia::getRecorrenciaId)
                .containsExactly(salarioDaAna);
    }

    @Test
    void ultimoMesConfirmadoIgnoraPendentesEPulados() {
        assertThat(repository.ultimoMesConfirmado(salarioDaAna, ana)).isEmpty();

        repository.salvar(confirmada(JANEIRO));
        repository.salvar(confirmada(JANEIRO.plusMonths(1)));
        repository.salvar(Ocorrencia.nova(ana, salarioDaAna, JANEIRO.plusMonths(2), clock));
        Ocorrencia pulada = Ocorrencia.nova(ana, salarioDaAna, JANEIRO.plusMonths(3), clock);
        pulada.pular();
        repository.salvar(pulada);
        sincronizar();

        assertThat(repository.ultimoMesConfirmado(salarioDaAna, ana)).contains(JANEIRO.plusMonths(1));
        assertThat(repository.ultimoMesConfirmado(salarioDaAna, bia)).isEmpty();
    }

    private Ocorrencia confirmada(YearMonth mes) {
        UUID contaId = recorrenciaRepository
                .buscarPorId(salarioDaAna, ana)
                .orElseThrow()
                .getContaId();
        Lancamento lancamento = Lancamento.criar(
                ana,
                contaId,
                TipoLancamento.RECEITA,
                new BigDecimal("4000.00"),
                LocalDate.of(2026, 12, 14),
                "Salário",
                null,
                false,
                LocalDate.of(2026, 12, 14),
                clock);
        lancamentoRepository.salvar(lancamento);
        Ocorrencia ocorrencia = Ocorrencia.nova(ana, salarioDaAna, mes, clock);
        ocorrencia.confirmar(lancamento.getId());
        return ocorrencia;
    }

    private UUID usuario(String email) {
        Usuario usuario = Usuario.cadastrar(email, email, "{bcrypt}x", clock);
        usuarioRepository.salvar(usuario);
        return usuario.getId();
    }

    private UUID salario(UUID userId) {
        Conta conta = Conta.criar(
                userId,
                "Nubank",
                TipoConta.CORRENTE,
                null,
                null,
                new BigDecimal("100.00"),
                LocalDate.of(2026, 12, 14),
                clock);
        contaRepository.salvar(conta);
        Recorrencia r = Recorrencia.reconstituir(
                UUID.randomUUID(),
                userId,
                conta.getId(),
                null,
                null,
                "Salário",
                TipoMovimento.RECEITA,
                new BigDecimal("4000.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaUtil(5),
                YearMonth.of(2026, 12),
                null,
                Instant.now(clock));
        recorrenciaRepository.salvar(r);
        sincronizar();
        return r.getId();
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }
}
