package br.com.contai.api.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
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
 * Promoção a ADMIN pela API, com o filtro de segurança real (issue #93). Mesma configuração do
 * AuthIntegracaoTest, então o Spring reaproveita o contexto e o banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PromoverAdminIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    SessoesDeTeste sessoes;

    @BeforeEach
    void criarSessoes() {
        sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
    }

    /** {@code POST /api/admin/usuarios/{id}/<acao>} com a sessão de quem está passado, não do ADMIN. */
    private MvcTestResult acaoComo(UsuarioLogado quem, String acao, UUID id) {
        return mvc.post()
                .uri("/api/admin/usuarios/{id}/" + acao, id)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    private Usuario salvo(UUID id) {
        return usuarioRepository.buscarPorId(id).orElseThrow();
    }

    @Test
    void promovidoAcessaRotasDeAdminSemEntrarDeNovo() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(usuario.sessao().access()))
                .hasStatus(403);

        assertThat(sessoes.acaoAdmin("promover", usuario.id()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.papel")
                .isEqualTo("ADMIN");

        // O papel vem do banco a cada requisição: o mesmo access token já vale como ADMIN.
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(usuario.sessao().access()))
                .hasStatusOk();
        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.papel")
                .isEqualTo("ADMIN");
        // E a sessão não foi derrubada: o refresh continua valendo.
        assertThat(sessoes.refresh(usuario.sessao().refresh())).hasStatusOk();
    }

    @Test
    void usuarioComumNaoPromoveASiMesmo() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();

        assertThat(acaoComo(usuario, "promover", usuario.id())).hasStatus(403);

        assertThat(salvo(usuario.id()).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void usuarioComumNaoPromoveOutroUsuario() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        UsuarioLogado outro = sessoes.usuarioAprovado();

        assertThat(acaoComo(usuario, "promover", outro.id())).hasStatus(403);

        assertThat(salvo(outro.id()).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void pendenteNaoPodeSerPromovido() {
        UsuarioLogado pendente = sessoes.usuarioPendente();

        assertThat(sessoes.acaoAdmin("promover", pendente.id()))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Só é possível promover um usuário aprovado.");
        assertThat(salvo(pendente.id()).getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void quemJaEhAdminRecebe422() {
        UsuarioLogado admin = sessoes.admin();

        assertThat(sessoes.acaoAdmin("promover", admin.id()))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Usuário já é administrador.");
    }

    @Test
    void usuarioInexistenteRecebe404() {
        assertThat(sessoes.acaoAdmin("promover", UUID.randomUUID())).hasStatus(404);
    }

    /** O roteiro da produção: a conta pessoal promovida bloqueia o ADMIN que a promoveu. */
    @Test
    void promovidoBloqueiaOAdminQueOPromoveuEEsteContinuaAdmin() {
        UsuarioLogado admin = sessoes.admin();
        UsuarioLogado pessoal = sessoes.usuarioAprovado();
        assertThat(sessoes.acaoAdmin("promover", pessoal.id())).hasStatusOk();

        assertThat(acaoComo(pessoal, "bloquear", admin.id()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("BLOQUEADO");

        // O ADMIN bloqueado perde a sessão na hora, mas mantém o papel: a inicialização não cria outro.
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(admin.sessao().access()))
                .hasStatus(401);
        assertThat(salvo(admin.id()).getSituacao()).isEqualTo(Situacao.BLOQUEADO);
        assertThat(salvo(admin.id()).getPapel()).isEqualTo(Papel.ADMIN);
    }
}
