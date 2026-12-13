package br.com.contai.api.usuario;

import static br.com.contai.api.support.SessoesDeTeste.SENHA;
import static br.com.contai.api.support.SessoesDeTeste.sessaoDe;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.Sessao;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.application.usuario.usecase.RelogioAjustavel;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Regras de autenticação que dependem de o tempo passar (ADR 0018, issue #63): o travamento por erros
 * de senha expira em 15 minutos e o reuso de refresh token depois de 30 segundos revoga a família.
 *
 * <p>Fica separado do AuthIntegracaoTest porque troca o Clock da aplicação por um que o teste avança
 * à mão. Isso cria outro contexto do Spring (com outro container), mas evita que avançar o relógio
 * aqui afete os testes de lá. Os testes desta classe só avançam o relógio, nunca voltam, então a ordem
 * em que rodam não importa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, AuthTempoIntegracaoTest.RelogioDoTeste.class})
class AuthTempoIntegracaoTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioDoTeste {

        /** @Primary: quem pede um Clock recebe este, no lugar do Clock.systemUTC() do RelogioConfig. */
        @Bean
        @Primary
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel(Instant.now());
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    RelogioAjustavel relogio;

    SessoesDeTeste sessoes;

    @BeforeEach
    void criarSessoes() {
        sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, relogio);
    }

    @Test
    void travamentoPorErrosDeSenhaExpiraSozinhoEm15Minutos() {
        String email = sessoes.cadastrar();
        for (int i = 0; i < 5; i++) {
            assertThat(sessoes.login(email, "senha-errada-123")).hasStatus(401);
        }

        relogio.avancar(Duration.ofMinutes(14));
        assertThat(sessoes.login(email, SENHA)).hasStatus(401);

        relogio.avancar(Duration.ofMinutes(1).plusSeconds(1));
        assertThat(sessoes.login(email, SENHA)).hasStatusOk();
    }

    @Test
    void reusoDoRefreshDepoisDe30SegundosRevogaAFamiliaInteira() {
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());
        Sessao renovada = sessaoDe(sessoes.refresh(sessao.refresh()));

        relogio.avancar(Duration.ofSeconds(31));

        // Token antigo de volta depois da tolerância: pode ser roubo, então a família inteira cai,
        // inclusive o token novo que o dono legítimo tem
        assertThat(sessoes.refresh(sessao.refresh())).hasStatus(401);
        assertThat(sessoes.refresh(renovada.refresh())).hasStatus(401);
    }

    @Test
    void reusoDoRefreshAos29SegundosAindaETolerado() {
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());
        Sessao renovada = sessaoDe(sessoes.refresh(sessao.refresh()));

        relogio.avancar(Duration.ofSeconds(29));

        assertThat(sessoes.refresh(sessao.refresh())).hasStatus(401);
        assertThat(sessoes.refresh(renovada.refresh())).hasStatusOk();
    }
}
