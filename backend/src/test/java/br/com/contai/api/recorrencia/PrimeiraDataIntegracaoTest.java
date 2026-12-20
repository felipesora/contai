package br.com.contai.api.recorrencia;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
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
 * Primeira data de uma recorrência ainda não criada (issue #167). O relógio é o real, então o início é o mês que vem:
 * a data nunca passou, seja qual for o dia em que o teste roda. Os casos que dependem de hoje ficam no teste do caso
 * de uso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PrimeiraDataIntegracaoTest {

    private static final String ROTA = "/api/recorrencias/primeira-data";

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

    UsuarioLogado usuario;
    YearMonth proximo;

    @BeforeEach
    void entrar() {
        usuario = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock).usuarioAprovado();
        proximo = YearMonth.from(calendario.hoje()).plusMonths(1);
    }

    private MvcTestResult buscar(String parametros) {
        return mvc.get()
                .uri(ROTA + "?" + parametros)
                .cookie(usuario.sessao().access())
                .exchange();
    }

    @Test
    void respondeOMesADataEQueAindaNaoPassou() {
        LocalDate data = RegraDeData.diaUtil(5).dataEm(proximo, TipoMovimento.RECEITA);

        MvcTestResult resultado =
                buscar("tipo=RECEITA&frequencia=MENSAL&regraTipo=DIA_UTIL&regraNumero=5&inicio=" + proximo);

        assertThat(resultado).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"mesReferencia":"%s","data":"%s","jaPassou":false}""".formatted(proximo, data));
    }

    @Test
    void anualNoUltimoDiaDoMesSemNumero() {
        YearMonth referencia = proximo.plusMonths(2);

        MvcTestResult resultado = buscar("tipo=DESPESA&frequencia=ANUAL&mesDoAno=%d&regraTipo=ULTIMO_DIA&inicio=%s"
                .formatted(referencia.getMonthValue(), proximo));

        assertThat(resultado)
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.mesReferencia")
                .isEqualTo(referencia.toString());
    }

    @Test
    void regraInvalidaResponde422ComAMensagemDaCriacao() {
        MvcTestResult resultado =
                buscar("tipo=RECEITA&frequencia=MENSAL&regraTipo=DIA_UTIL&regraNumero=16&inicio=" + proximo);

        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo("O dia útil deve ser de 1 a 15.");
    }

    @Test
    void parametroFaltandoResponde422() {
        MvcTestResult resultado = buscar("tipo=RECEITA&regraTipo=DIA_FIXO&regraNumero=10&inicio=" + proximo);

        assertThat(resultado).hasStatus(422);
        assertThat(resultado)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Informe a frequência: mensal ou anual.");
    }

    @Test
    void semSessaoResponde401() {
        assertThat(mvc.get()
                        .uri(ROTA + "?tipo=RECEITA&frequencia=MENSAL&regraTipo=DIA_FIXO&regraNumero=10&inicio="
                                + proximo))
                .hasStatus(401);
    }

    @Test
    void noCartaoADataNaoPassaParaDiaDeBanco() {
        String netflix = "tipo=DESPESA&frequencia=MENSAL&regraTipo=DIA_FIXO&regraNumero=15&inicio=" + proximo;

        assertThat(buscar(netflix + "&noCartao=true"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.data")
                .isEqualTo(proximo.atDay(15).toString());
    }
}
