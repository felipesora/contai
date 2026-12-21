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
 * {@code GET /api/painel/vencimentos} com o banco e o filtro de segurança reais (issue #186). O relógio é o real, então
 * a recorrência fica no cartão, que cobra no próprio dia, mesmo no fim de semana: com o dia de hoje, ela vence hoje.
 * Ordem, período, faturas e ajustes estão no ProximosVencimentosUseCaseTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PainelVencimentosIntegracaoTest {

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

    private record Montado(UUID cartao, UUID categoria, UUID recorrencia) {}

    /** Streaming de 40,00 no cartão, só neste mês, no dia de hoje. */
    private Montado montarDe(UsuarioLogado quem) {
        UUID conta = api.conta(quem, "3000.00");
        UUID cartao = api.cartao(quem, "Nubank", conta);
        UUID categoria = api.categoria(quem, "Streaming", "DESPESA");
        MvcTestResult criada =
                api.criarRecorrencia(quem, """
                {"nome":"Streaming","tipo":"DESPESA","valor":"-40.00","cartaoId":"%s","categoriaId":"%s",
                 "frequencia":"MENSAL","regra":{"tipo":"DIA_FIXO","numero":%d},"inicio":"%s","fim":"%s"}""".formatted(cartao, categoria, hoje.getDayOfMonth(), mesAtual, mesAtual));
        assertThat(criada).hasStatus(201);
        return new Montado(cartao, categoria, UUID.fromString(ApiFinanceira.ler(criada, "$.id")));
    }

    @Test
    void recorrenciaNoCartaoQueVenceHoje() {
        Montado montado = montarDe(a);

        assertThat(api.vencimentos(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                [{"tipo":"RECORRENCIA","atrasado":false,"data":"%s","nome":"Streaming","movimento":"DESPESA",
                  "valor":"-40.00","conta":null,"cartao":{"id":"%s","nome":"Nubank"},
                  "categoria":{"id":"%s","nome":"Streaming"},"recorrenciaId":"%s","mesReferencia":"%s",
                  "acao":"CONFIRMAR","dataDaRegra":null}]""".formatted(
                        hoje, montado.cartao(), montado.categoria(), montado.recorrencia(), mesAtual));
    }

    @Test
    void semNadaPendenteVemListaVazia() {
        assertThat(api.vencimentos(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
    }

    @Test
    void semLoginE401() {
        assertThat(mvc.get().uri("/api/painel/vencimentos").exchange()).hasStatus(401);
    }

    @Test
    void nadaDeBApareceParaA() {
        montarDe(b);

        assertThat(api.vencimentos(a)).hasStatusOk().bodyJson().isStrictlyEqualTo("[]");
        assertThat(api.vencimentos(b))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].nome")
                .isEqualTo("Streaming");
    }
}
