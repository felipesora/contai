package br.com.contai.api.conta;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.ContasNoPassado;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Isolamento entre usuários (ADR 0010, issue #87): o usuário A não lê, edita nem exclui conta, lançamento
 * ou transferência do B, e não transfere de nem para conta do B. A resposta é sempre 404, como se o
 * recurso não existisse, e o dado do B fica como estava.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoContasELancamentosIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    @Autowired
    Calendario calendario;

    @Autowired
    JdbcTemplate jdbc;

    ApiFinanceira api;
    ContasNoPassado contasNoPassado;
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate hoje;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        contasNoPassado = new ContasNoPassado(jdbc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    // ---------- contas ----------

    @Test
    void aNaoVeContaDoBNaLista() {
        UUID contaDeB = api.conta(b, "100.00");

        assertThat(api.listarContas(a))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(contaDeB))
                .asArray()
                .isEmpty();
    }

    @Test
    void aNaoLeExtratoDeContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.listarLancamentos(a, contaDeB, YearMonth.from(hoje)));
    }

    @Test
    void aNaoEditaNemCorrigeSaldoDeContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.editarConta(a, contaDeB, "Invadida"));
        naoEncontrado(api.corrigirSaldo(a, contaDeB, "999.99"));
        naoEncontrado(api.lancamentosDeHoje(a, contaDeB));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void aNaoArquivaNemExcluiContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.arquivarConta(a, contaDeB));
        naoEncontrado(api.excluirConta(a, contaDeB));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void aNaoVeNemDesarquivaContaArquivadaDoB() {
        UUID contaDeB = api.conta(b, "100.00");
        assertThat(api.arquivarConta(b, contaDeB)).hasStatus(204);

        assertThat(api.listarContasArquivadas(a))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(contaDeB))
                .asArray()
                .isEmpty();
        naoEncontrado(api.desarquivarConta(a, contaDeB));

        assertThat(api.listarContasArquivadas(b))
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(contaDeB))
                .asArray()
                .hasSize(1);
    }

    // ---------- lançamentos ----------

    @Test
    void aNaoLancaEmContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.criarLancamento(a, contaDeB, "DESPESA", "-50.00", hoje, "Invasão"));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void aNaoEditaNemExcluiLancamentoDoB() {
        UUID contaDeB = api.conta(b, "100.00");
        contasNoPassado.informadaEm(contaDeB, hoje.minusDays(3));
        UUID lancamentoDeB = api.despesa(b, contaDeB, hoje);

        naoEncontrado(api.editarLancamento(a, lancamentoDeB, "-1.00", hoje));
        naoEncontrado(api.excluirLancamento(a, lancamentoDeB));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("90.00");
    }

    // ---------- transferências ----------

    @Test
    void aNaoEditaNemExcluiTransferenciaDoB() {
        UUID origem = api.conta(b, "100.00");
        UUID destino = api.conta(b, "0.00");
        contasNoPassado.informadaEm(origem, hoje.minusDays(3));
        contasNoPassado.informadaEm(destino, hoje.minusDays(3));
        UUID transferenciaDeB = api.transferencia(b, origem, destino, "40.00", hoje);

        naoEncontrado(api.editarTransferencia(a, transferenciaDeB, "1.00", hoje));
        naoEncontrado(api.editarTransferencia(a, transferenciaDeB, "1.00", hoje, true, true));
        naoEncontrado(api.excluirTransferencia(a, transferenciaDeB));

        assertThat(api.saldoAtual(b, origem)).isEqualTo("60.00");
        assertThat(api.saldoAtual(b, destino)).isEqualTo("40.00");
    }

    @Test
    void aNaoTransfereParaContaDoB() {
        UUID contaDeA = api.conta(a, "100.00");
        UUID contaDeB = api.conta(b, "0.00");

        naoEncontrado(api.criarTransferencia(a, contaDeA, contaDeB, "50.00", hoje));
        naoEncontrado(api.criarTransferencia(a, contaDeA, contaDeB, "50.00", hoje, true, true));

        assertThat(api.saldoAtual(a, contaDeA)).isEqualTo("100.00");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("0.00");
    }

    @Test
    void aNaoTransfereDeContaDoB() {
        UUID contaDeA = api.conta(a, "0.00");
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.criarTransferencia(a, contaDeB, contaDeA, "50.00", hoje));
        naoEncontrado(api.criarTransferencia(a, contaDeB, contaDeA, "50.00", hoje, true, true));

        assertThat(api.saldoAtual(a, contaDeA)).isEqualTo("0.00");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    // ---------- lançamentos do mês (#135) ----------

    @Test
    void aNaoVeLancamentoContaNemCategoriaDoBNosLancamentosDoMes() {
        UUID contaDeA = api.conta(a, "100.00");
        UUID despesaDeA = api.lancamento(a, contaDeA, "DESPESA", "-10.00", hoje, null);
        UUID contaDeB = api.conta(b, "1000.00");
        UUID outraDeB = api.conta(b, "0.00");
        UUID categoriaDeB = api.categoria(b, "Pets", "DESPESA");
        UUID despesaDeB = api.lancamento(b, contaDeB, "DESPESA", "-70.00", hoje, categoriaDeB);
        UUID transferenciaDeB = api.transferencia(b, contaDeB, outraDeB, "50.00", hoje);

        MvcTestResult resultado = api.lancamentosDoMes(a, YearMonth.from(hoje));

        assertThat(resultado).hasStatusOk();
        assertThat(resultado).bodyJson().extractingPath("$[*].id").asArray().containsExactly(despesaDeA.toString());
        assertThat(ApiFinanceira.corpo(resultado))
                .doesNotContain(
                        contaDeB.toString(),
                        outraDeB.toString(),
                        categoriaDeB.toString(),
                        despesaDeB.toString(),
                        transferenciaDeB.toString());
    }

    @Test
    void idInexistenteTambemE404() {
        UUID qualquer = UUID.randomUUID();

        naoEncontrado(api.editarConta(a, qualquer, "Nada"));
        naoEncontrado(api.excluirLancamento(a, qualquer));
        naoEncontrado(api.excluirTransferencia(a, qualquer));
    }
}
