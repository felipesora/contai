package br.com.contai.api.conta;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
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

    ApiFinanceira api;
    UsuarioLogado a;
    UsuarioLogado b;
    LocalDate amanha;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        amanha = calendario.hoje().plusDays(1);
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

        naoEncontrado(api.listarLancamentos(a, contaDeB, YearMonth.from(amanha)));
    }

    @Test
    void aNaoEditaNemCorrigeSaldoDeContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.editarConta(a, contaDeB, "Invadida"));
        naoEncontrado(api.corrigirSaldo(a, contaDeB, "999.99"));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void aNaoArquivaNemExcluiContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.arquivarConta(a, contaDeB));
        naoEncontrado(api.excluirConta(a, contaDeB));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    // ---------- lançamentos ----------

    @Test
    void aNaoLancaEmContaDoB() {
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.criarLancamento(a, contaDeB, "DESPESA", "-50.00", amanha, "Invasão"));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void aNaoEditaNemExcluiLancamentoDoB() {
        UUID contaDeB = api.conta(b, "100.00");
        UUID lancamentoDeB = api.despesa(b, contaDeB, amanha);

        naoEncontrado(api.editarLancamento(a, lancamentoDeB, "-1.00", amanha));
        naoEncontrado(api.excluirLancamento(a, lancamentoDeB));

        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("90.00");
    }

    // ---------- transferências ----------

    @Test
    void aNaoEditaNemExcluiTransferenciaDoB() {
        UUID origem = api.conta(b, "100.00");
        UUID destino = api.conta(b, "0.00");
        UUID transferenciaDeB = api.transferencia(b, origem, destino, "40.00", amanha);

        naoEncontrado(api.editarTransferencia(a, transferenciaDeB, "1.00", amanha));
        naoEncontrado(api.excluirTransferencia(a, transferenciaDeB));

        assertThat(api.saldoAtual(b, origem)).isEqualTo("60.00");
        assertThat(api.saldoAtual(b, destino)).isEqualTo("40.00");
    }

    @Test
    void aNaoTransfereParaContaDoB() {
        UUID contaDeA = api.conta(a, "100.00");
        UUID contaDeB = api.conta(b, "0.00");

        naoEncontrado(api.criarTransferencia(a, contaDeA, contaDeB, "50.00", amanha));

        assertThat(api.saldoAtual(a, contaDeA)).isEqualTo("100.00");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("0.00");
    }

    @Test
    void aNaoTransfereDeContaDoB() {
        UUID contaDeA = api.conta(a, "0.00");
        UUID contaDeB = api.conta(b, "100.00");

        naoEncontrado(api.criarTransferencia(a, contaDeB, contaDeA, "50.00", amanha));

        assertThat(api.saldoAtual(a, contaDeA)).isEqualTo("0.00");
        assertThat(api.saldoAtual(b, contaDeB)).isEqualTo("100.00");
    }

    @Test
    void idInexistenteTambemE404() {
        UUID qualquer = UUID.randomUUID();

        naoEncontrado(api.editarConta(a, qualquer, "Nada"));
        naoEncontrado(api.excluirLancamento(a, qualquer));
        naoEncontrado(api.excluirTransferencia(a, qualquer));
    }
}
