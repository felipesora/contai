package br.com.contai.api.painel;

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
 * {@code GET /api/painel/faturas-previstas} com o banco e o filtro de segurança reais (issue #255). O relógio é o real:
 * uma recorrência de hoje sempre cai na fatura que recebe as compras de hoje. As regras estão no
 * FaturasPrevistasUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelFaturasPrevistasIntegracaoTest {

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
    LocalDate hoje;
    YearMonth mesAtual;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
        hoje = calendario.hoje();
        mesAtual = YearMonth.from(hoje);
    }

    /** Um cartão com streaming de 40,00, só neste mês, no dia de hoje; devolve o cartão. */
    private UUID montarDe(UsuarioLogado quem) {
        UUID cartao = api.cartao(quem, "Nubank", api.conta(quem, "3000.00"));
        MvcTestResult criada =
                api.criarRecorrencia(quem, """
                {"nome":"Streaming","tipo":"DESPESA","valor":"-40.00","cartaoId":"%s","frequencia":"MENSAL",
                 "regra":{"tipo":"DIA_FIXO","numero":%d},"inicio":"%s","fim":"%s"}""".formatted(cartao, hoje.getDayOfMonth(), mesAtual, mesAtual));
        assertThat(criada).hasStatus(201);
        return cartao;
    }

    @Test
    void aRecorrenciaPendenteEntraNaPrevisaoDaFaturaAtual() {
        UUID cartao = montarDe(a);
        String faturaAtual = ApiFinanceira.ler(api.listarCartoes(a), "$[0].faturaAtual.mesReferencia");

        assertThat(api.faturasPrevistas(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"cartaoId":"%s","mesReferencia":"%s","totalPrevisto":"-40.00","totalDasRecorrencias":"-40.00",
                  "quantidadeDeRecorrencias":1}]""".formatted(
                        cartao, faturaAtual));
    }

    @Test
    void semCartaoVemListaVazia() {
        assertThat(api.faturasPrevistas(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get().uri("/api/painel/faturas-previstas").exchange()).hasStatus(401);
    }

    @Test
    void nadaDeBApareceParaA() {
        UUID cartaoDeB = montarDe(b);

        assertThat(api.faturasPrevistas(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
        assertThat(api.faturasPrevistas(b))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].cartaoId")
                .isEqualTo(cartaoDeB.toString());
    }
}
