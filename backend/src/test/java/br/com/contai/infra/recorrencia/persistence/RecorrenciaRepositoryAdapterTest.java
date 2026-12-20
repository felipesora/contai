package br.com.contai.infra.recorrencia.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.categoria.persistence.CategoriaRepositoryAdapter;
import br.com.contai.infra.conta.persistence.ContaRepositoryAdapter;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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
    CategoriaRepositoryAdapter.class,
    RecorrenciaRepositoryAdapter.class
})
class RecorrenciaRepositoryAdapterTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);

    @Autowired
    RecorrenciaRepository repository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    ContaRepository contaRepository;

    @Autowired
    CategoriaRepository categoriaRepository;

    @Autowired
    TestEntityManager em;

    private UUID ana;
    private UUID bia;
    private UUID contaDaAna;
    private UUID contaDaBia;

    @BeforeEach
    void criarUsuariosEContas() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
        contaDaAna = conta(ana);
        contaDaBia = conta(bia);
    }

    private UUID usuario(String email) {
        Usuario usuario = Usuario.cadastrar(email, email, "{bcrypt}x", clock);
        usuarioRepository.salvar(usuario);
        return usuario.getId();
    }

    private UUID conta(UUID userId) {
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
        return conta.getId();
    }

    private UUID categoria(UUID userId, TipoCategoria tipo, String nome) {
        Categoria categoria = Categoria.criar(userId, nome, tipo, clock);
        categoriaRepository.salvar(categoria);
        return categoria.getId();
    }

    /** Direto pelo reconstituir, para gravar início e fim no passado, como uma recorrência encerrada. */
    private Recorrencia guardar(
            UUID userId, UUID contaId, UUID categoriaId, String nome, YearMonth inicio, YearMonth fim) {
        Recorrencia r = Recorrencia.reconstituir(
                UUID.randomUUID(),
                userId,
                contaId,
                null,
                categoriaId,
                nome,
                TipoMovimento.DESPESA,
                new BigDecimal("-1500.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(10),
                inicio,
                fim,
                Instant.now(clock));
        repository.salvar(r);
        sincronizar();
        return r;
    }

    private Recorrencia guardar(UUID userId, UUID contaId, String nome, YearMonth fim) {
        return guardar(userId, contaId, null, nome, YearMonth.of(2026, 1), fim);
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @Test
    void salvaEDevolveTodosOsCamposDaAnual() {
        UUID ipva = categoria(ana, TipoCategoria.DESPESA, "Impostos");
        Recorrencia salva = Recorrencia.reconstituir(
                UUID.randomUUID(),
                ana,
                contaDaAna,
                null,
                ipva,
                "IPVA",
                TipoMovimento.DESPESA,
                new BigDecimal("-1800.50"),
                Frequencia.ANUAL,
                3,
                RegraDeData.diaUtil(5),
                YearMonth.of(2027, 1),
                YearMonth.of(2030, 12),
                Instant.now(clock));
        repository.salvar(salva);
        sincronizar();

        Recorrencia lida = repository.buscarPorId(salva.getId(), ana).orElseThrow();

        assertThat(lida.getUserId()).isEqualTo(ana);
        assertThat(lida.getContaId()).isEqualTo(contaDaAna);
        assertThat(lida.getCategoriaId()).isEqualTo(ipva);
        assertThat(lida.getNome()).isEqualTo("IPVA");
        assertThat(lida.getTipo()).isEqualTo(TipoMovimento.DESPESA);
        assertThat(lida.getValor()).isEqualByComparingTo("-1800.50");
        assertThat(lida.getFrequencia()).isEqualTo(Frequencia.ANUAL);
        assertThat(lida.getMesDoAno()).isEqualTo(3);
        assertThat(lida.getRegra()).isEqualTo(RegraDeData.diaUtil(5));
        assertThat(lida.getInicio()).isEqualTo(YearMonth.of(2027, 1));
        assertThat(lida.getFim()).isEqualTo(YearMonth.of(2030, 12));
        assertThat(lida.getCriadoEm()).isEqualTo(Instant.now(clock).truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void salvaMensalNoUltimoDiaSemCategoriaNemFim() {
        Recorrencia salva = guardar(ana, contaDaAna, null, "Aluguel", DEZEMBRO, null);

        Recorrencia lida = repository.buscarPorId(salva.getId(), ana).orElseThrow();

        assertThat(lida.getMesDoAno()).isNull();
        assertThat(lida.getCategoriaId()).isNull();
        assertThat(lida.getFim()).isNull();
        assertThat(lida.getRegra()).isEqualTo(RegraDeData.diaFixo(10));
    }

    @Test
    void recorrenciaDeOutroUsuarioNaoEEncontrada() {
        Recorrencia daAna = guardar(ana, contaDaAna, "Aluguel", null);

        assertThat(repository.buscarPorId(daAna.getId(), bia)).isEmpty();
    }

    @Test
    void naoEncerradasSaoAsSemFimOuComFimNoMesAtualOuDepoisEmOrdemDeNome() {
        guardar(ana, contaDaAna, "Salário", null);
        guardar(ana, contaDaAna, "Internet", DEZEMBRO);
        guardar(ana, contaDaAna, "Aluguel", YearMonth.of(2027, 6));
        guardar(ana, contaDaAna, "Academia", DEZEMBRO.minusMonths(1));
        guardar(bia, contaDaBia, "Salário da Bia", null);

        assertThat(repository.listarNaoEncerradas(ana, DEZEMBRO))
                .extracting(Recorrencia::getNome)
                .containsExactly("Aluguel", "Internet", "Salário");
    }

    @Test
    void encerradasSaoSoAsComFimAntesDoMesAtualEmOrdemDeNome() {
        guardar(ana, contaDaAna, "Salário", null);
        guardar(ana, contaDaAna, "Internet", DEZEMBRO);
        guardar(ana, contaDaAna, "Curso", YearMonth.of(2026, 3));
        guardar(ana, contaDaAna, "Academia", DEZEMBRO.minusMonths(1));
        guardar(bia, contaDaBia, "Encerrada da Bia", YearMonth.of(2026, 3));

        assertThat(repository.listarEncerradas(ana, DEZEMBRO))
                .extracting(Recorrencia::getNome)
                .containsExactly("Academia", "Curso");
    }

    @Test
    void existePorContaEPorCategoriaSoDoUsuario() {
        UUID moradia = categoria(ana, TipoCategoria.DESPESA, "Moradia");
        UUID outra = categoria(ana, TipoCategoria.DESPESA, "Outra");
        guardar(ana, contaDaAna, moradia, "Aluguel", YearMonth.of(2026, 1), DEZEMBRO.minusMonths(1));

        assertThat(repository.existePorConta(contaDaAna, ana)).isTrue();
        assertThat(repository.existePorConta(contaDaAna, bia)).isFalse();
        assertThat(repository.existePorConta(contaDaBia, bia)).isFalse();
        assertThat(repository.existePorCategoria(moradia, ana)).isTrue();
        assertThat(repository.existePorCategoria(moradia, bia)).isFalse();
        assertThat(repository.existePorCategoria(outra, ana)).isFalse();
    }

    @Test
    void salvarDeNovoAtualizaARecorrencia() {
        Recorrencia r = guardar(ana, contaDaAna, "Aluguel", null);
        Conta conta = contaRepository.buscarPorId(contaDaAna, ana).orElseThrow();

        r.editar("Aluguel novo", new BigDecimal("-1600.00"), conta, null, null, RegraDeData.ultimoDia(), DEZEMBRO);
        repository.salvar(r);
        sincronizar();

        Recorrencia lida = repository.buscarPorId(r.getId(), ana).orElseThrow();
        assertThat(lida.getNome()).isEqualTo("Aluguel novo");
        assertThat(lida.getValor()).isEqualByComparingTo("-1600.00");
        assertThat(lida.getRegra()).isEqualTo(RegraDeData.ultimoDia());
    }

    @Test
    void encerrarGravaOFim() {
        Recorrencia r = guardar(ana, contaDaAna, "Aluguel", null);

        r.encerrar(YearMonth.of(2027, 3), null, DEZEMBRO);
        repository.salvar(r);
        sincronizar();

        assertThat(repository.buscarPorId(r.getId(), ana).orElseThrow().getFim())
                .isEqualTo(YearMonth.of(2027, 3));
    }

    @Test
    void excluirApagaARecorrencia() {
        Recorrencia r = guardar(ana, contaDaAna, "Aluguel", null);
        Recorrencia outra = guardar(ana, contaDaAna, "Luz", null);

        repository.excluir(r);
        sincronizar();

        assertThat(repository.buscarPorId(r.getId(), ana)).isEmpty();
        assertThat(repository.buscarPorId(outra.getId(), ana)).isPresent();
    }

    @Test
    void buscarTravandoDentroDaTransacaoSoAchaADoUsuario() {
        // O DataJpaTest roda dentro de uma transação, então o MANDATORY é atendido
        Recorrencia r = guardar(ana, contaDaAna, "Aluguel", null);

        assertThat(repository.buscarPorIdTravando(r.getId(), ana)).isPresent();
        assertThat(repository.buscarPorIdTravando(r.getId(), bia)).isEmpty();
    }
}
