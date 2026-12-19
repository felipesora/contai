package br.com.contai.infra.conta.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import br.com.contai.infra.usuario.persistence.UsuarioRepositoryAdapter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
@Import({TestcontainersConfiguration.class, UsuarioRepositoryAdapter.class, ContaRepositoryAdapter.class})
class ContaRepositoryAdapterTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);

    @Autowired
    ContaRepository repository;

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

    private Conta conta(UUID userId, String nome) {
        Conta conta =
                Conta.criar(userId, nome, TipoConta.CORRENTE, "Banco", null, new BigDecimal("4100.00"), DIA_14, clock);
        repository.salvar(conta);
        sincronizar();
        return conta;
    }

    private void sincronizar() {
        em.flush();
        em.clear();
    }

    @Test
    void salvaEDevolveTodosOsCampos() {
        Conta salva = conta(ana, "Nubank");

        Conta lida = repository.buscarPorId(salva.getId(), ana).orElseThrow();

        assertThat(lida.getNome()).isEqualTo("Nubank");
        assertThat(lida.getTipo()).isEqualTo(TipoConta.CORRENTE);
        assertThat(lida.getSaldoInformado()).isEqualByComparingTo("4100.00");
        assertThat(lida.getDataReferencia()).isEqualTo(DIA_14);
        assertThat(lida.isArquivada()).isFalse();
    }

    @Test
    void contaDeOutroUsuarioNaoEEncontrada() {
        Conta daAna = conta(ana, "Nubank");

        assertThat(repository.buscarPorId(daAna.getId(), bia)).isEmpty();
    }

    @Test
    void listarAtivasTrazSoAsNaoArquivadasDoUsuarioEmOrdemDeNome() {
        conta(ana, "Nubank");
        conta(ana, "Inter");
        Conta arquivada = conta(ana, "Antiga");
        arquivada.arquivar();
        repository.salvar(arquivada);
        conta(bia, "Conta da Bia");
        sincronizar();

        assertThat(repository.listarAtivas(ana)).extracting(Conta::getNome).containsExactly("Inter", "Nubank");
    }

    @Test
    void listarArquivadasTrazSoAsArquivadasDoUsuarioEmOrdemDeNome() {
        conta(ana, "Nubank");
        for (String nome : new String[] {"Poupança", "Antiga"}) {
            Conta arquivada = conta(ana, nome);
            arquivada.arquivar();
            repository.salvar(arquivada);
        }
        Conta daBia = conta(bia, "Arquivada da Bia");
        daBia.arquivar();
        repository.salvar(daBia);
        sincronizar();

        assertThat(repository.listarArquivadas(ana)).extracting(Conta::getNome).containsExactly("Antiga", "Poupança");
    }

    @Test
    void buscarPorIdsTrazArquivadaEDeixaForaContaDeOutroUsuario() {
        Conta nubank = conta(ana, "Nubank");
        Conta antiga = conta(ana, "Antiga");
        antiga.arquivar();
        repository.salvar(antiga);
        conta(ana, "Não pedida");
        Conta daBia = conta(bia, "Conta da Bia");
        sincronizar();

        assertThat(repository.buscarPorIds(List.of(nubank.getId(), antiga.getId(), daBia.getId()), ana))
                .extracting(Conta::getNome, Conta::isArquivada)
                .containsExactlyInAnyOrder(tuple("Nubank", false), tuple("Antiga", true));
        assertThat(repository.buscarPorIds(List.of(), ana)).isEmpty();
    }

    @Test
    void salvarDeNovoAtualizaAConta() {
        Conta conta = conta(ana, "Nubank");

        conta.corrigirSaldoDeHoje(new BigDecimal("3900.50"), DIA_14.plusDays(1));
        repository.salvar(conta);
        sincronizar();

        Conta lida = repository.buscarPorId(conta.getId(), ana).orElseThrow();
        assertThat(lida.getSaldoInformado()).isEqualByComparingTo("3900.50");
        assertThat(lida.getDataReferencia()).isEqualTo(DIA_14.plusDays(1));
    }

    @Test
    void excluiAConta() {
        Conta conta = conta(ana, "Nubank");

        repository.excluir(conta);
        sincronizar();

        assertThat(repository.buscarPorId(conta.getId(), ana)).isEmpty();
    }
}
