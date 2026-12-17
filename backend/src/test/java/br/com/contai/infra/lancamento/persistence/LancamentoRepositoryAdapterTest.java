package br.com.contai.infra.lancamento.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.OutraConta;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.conta.persistence.ContaRepositoryAdapter;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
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
    LancamentoRepositoryAdapter.class
})
class LancamentoRepositoryAdapterTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);

    @Autowired
    LancamentoRepository repository;

    @Autowired
    ContaRepository contaRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TestEntityManager em;

    private UUID ana;
    private UUID bia;
    private UUID nubank;
    private UUID inter;
    private UUID contaDaBia;

    @BeforeEach
    void criarUsuariosEContas() {
        ana = usuario("ana@exemplo.com");
        bia = usuario("bia@exemplo.com");
        nubank = conta(ana, "Nubank", "100.00");
        inter = conta(ana, "Inter", "200.00");
        contaDaBia = conta(bia, "Conta da Bia", "999.00");
        sincronizar();
    }

    private UUID usuario(String email) {
        Usuario usuario = Usuario.cadastrar(email, email, "{bcrypt}x", clock);
        usuarioRepository.salvar(usuario);
        return usuario.getId();
    }

    private UUID conta(UUID userId, String nome, String saldo) {
        Conta conta = Conta.criar(userId, nome, TipoConta.CORRENTE, null, null, new BigDecimal(saldo), DIA_14, clock);
        contaRepository.salvar(conta);
        repository.salvar(Lancamento.criarSaldoInicial(userId, conta.getId(), new BigDecimal(saldo), DIA_14, clock));
        return conta.getId();
    }

    private Lancamento lancar(UUID contaId, TipoLancamento tipo, String valor, LocalDate data) {
        Lancamento lancamento =
                Lancamento.criar(ana, contaId, tipo, new BigDecimal(valor), data, "Teste", false, data, clock);
        repository.salvar(lancamento);
        sincronizar();
        return lancamento;
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @Test
    void calcularSaldosSomaCadaContaNumaConsulta() {
        lancar(nubank, TipoLancamento.RECEITA, "50.25", DIA_14.plusDays(1));
        lancar(inter, TipoLancamento.DESPESA, "-30.00", DIA_14.plusDays(1));

        Map<UUID, BigDecimal> saldos = repository.calcularSaldos(List.of(nubank, inter), ana);

        assertThat(saldos).hasSize(2);
        assertThat(saldos.get(nubank)).isEqualByComparingTo("150.25");
        assertThat(saldos.get(inter)).isEqualByComparingTo("170.00");
    }

    @Test
    void calcularSaldosIgnoraContaDeOutroUsuario() {
        Map<UUID, BigDecimal> saldos = repository.calcularSaldos(List.of(nubank, contaDaBia), ana);

        assertThat(saldos).containsOnlyKeys(nubank);
    }

    @Test
    void calcularSaldosSemContasDevolveMapaVazio() {
        assertThat(repository.calcularSaldos(List.of(), ana)).isEmpty();
    }

    @Test
    void lancamentoDeOutroUsuarioNaoEEncontrado() {
        Lancamento daAna = lancar(nubank, TipoLancamento.RECEITA, "10.00", DIA_14);

        assertThat(repository.buscarPorId(daAna.getId(), ana)).isPresent();
        assertThat(repository.buscarPorId(daAna.getId(), bia)).isEmpty();
        assertThat(repository.listarPorConta(nubank, bia)).isEmpty();
    }

    @Test
    void listarPorContaEPeriodoTrazSoOMesEmOrdemDeData() {
        lancar(nubank, TipoLancamento.DESPESA, "-20.00", LocalDate.of(2026, 12, 20));
        lancar(nubank, TipoLancamento.RECEITA, "40.00", LocalDate.of(2026, 12, 5));
        lancar(nubank, TipoLancamento.DESPESA, "-90.00", LocalDate.of(2027, 1, 2));

        List<Lancamento> dezembro =
                repository.listarPorContaEPeriodo(nubank, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), ana);

        assertThat(dezembro)
                .extracting(Lancamento::getData)
                .containsExactly(LocalDate.of(2026, 12, 5), DIA_14, LocalDate.of(2026, 12, 20));
    }

    @Test
    void listarPorTransferenciaTrazAsDuasLinhas() {
        Transferencia t = Transferencia.criar(ana, nubank, inter, new BigDecimal("30.00"), DIA_14, null, DIA_14, clock);
        repository.salvar(t.saida());
        repository.salvar(t.entrada());
        sincronizar();

        List<Lancamento> linhas = repository.listarPorTransferencia(t.transferenciaId(), ana);

        assertThat(linhas).hasSize(2);
        assertThat(Transferencia.deLinhas(linhas).saida().getContaId()).isEqualTo(nubank);
        assertThat(repository.listarPorTransferencia(t.transferenciaId(), bia)).isEmpty();
    }

    @Test
    void buscarOutrasContasTrazAContaDaOutraLinhaComONomeMesmoArquivadaESoDoUsuario() {
        Transferencia primeira =
                Transferencia.criar(ana, nubank, inter, new BigDecimal("30.00"), DIA_14, null, DIA_14, clock);
        Transferencia segunda =
                Transferencia.criar(ana, inter, nubank, new BigDecimal("10.00"), DIA_14, null, DIA_14, clock);
        for (Transferencia t : List.of(primeira, segunda)) {
            repository.salvar(t.saida());
            repository.salvar(t.entrada());
        }
        Conta contaInter = contaRepository.buscarPorId(inter, ana).orElseThrow();
        contaInter.arquivar();
        contaRepository.salvar(contaInter);
        sincronizar();

        List<UUID> ids = List.of(primeira.transferenciaId(), segunda.transferenciaId());

        assertThat(repository.buscarOutrasContas(ids, nubank, ana))
                .containsExactlyInAnyOrder(
                        new OutraConta(primeira.transferenciaId(), inter, "Inter"),
                        new OutraConta(segunda.transferenciaId(), inter, "Inter"));
        assertThat(repository.buscarOutrasContas(ids, inter, ana))
                .extracting(OutraConta::nome)
                .containsOnly("Nubank");
        assertThat(repository.buscarOutrasContas(ids, contaDaBia, bia)).isEmpty();
        assertThat(repository.buscarOutrasContas(List.of(), nubank, ana)).isEmpty();
    }

    @Test
    void existeAlemDoSaldoInicialSoComOutroLancamento() {
        assertThat(repository.existeAlemDoSaldoInicial(nubank, ana)).isFalse();

        lancar(nubank, TipoLancamento.RECEITA, "1.00", DIA_14);

        assertThat(repository.existeAlemDoSaldoInicial(nubank, ana)).isTrue();
    }

    @Test
    void salvarDeNovoAtualizaOSaldoInicial() {
        Lancamento saldoInicial = repository.listarPorConta(nubank, ana).getFirst();

        saldoInicial.recalcularSaldoInicial(new BigDecimal("-35.10"), LocalDate.of(2026, 12, 1));
        repository.salvar(saldoInicial);
        sincronizar();

        Lancamento lido = repository.buscarPorId(saldoInicial.getId(), ana).orElseThrow();
        assertThat(lido.getValor()).isEqualByComparingTo("-35.10");
        assertThat(lido.getData()).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    void excluirPorContaApagaSoOsDaquelaConta() {
        repository.excluirPorConta(nubank, ana);
        sincronizar();

        assertThat(repository.listarPorConta(nubank, ana)).isEmpty();
        assertThat(repository.listarPorConta(inter, ana)).hasSize(1);
    }

    @Test
    void excluirApagaOLancamento() {
        Lancamento lancamento = lancar(nubank, TipoLancamento.RECEITA, "10.00", DIA_14);

        repository.excluir(lancamento);
        sincronizar();

        assertThat(repository.buscarPorId(lancamento.getId(), ana)).isEmpty();
    }
}
