package br.com.contai.api.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Fluxos de autenticação e autorização pela API, com o filtro de segurança real (ADR 0018). Cada teste
 * cria os próprios usuários com e-mail único, porque o banco é compartilhado entre os testes do contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthIntegracaoTest {

    private static final String SENHA = "senha-de-teste-123";
    private static final String NOVA_SENHA = "senha-nova-de-teste-456";

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    // ---------- sem sessão ----------

    @Test
    void semCookieRecebe401NoFormatoPadrao() {
        assertThat(mvc.get().uri("/api/auth/me"))
                .hasStatus(401)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("NAO_AUTENTICADO");
    }

    @Test
    void accessTokenForjadoRecebe401() {
        assertThat(mvc.get().uri("/api/auth/me").cookie(new Cookie("access_token", "nao-e-um-jwt")))
                .hasStatus(401);
    }

    @Test
    void postSemCsrfRecebe403NoFormatoPadrao() {
        assertThat(mvc.post()
                        .uri("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(email(), SENHA)))
                .hasStatus(403)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("ACESSO_NEGADO");
    }

    @Test
    void loginComSenhaErradaRecebe401() {
        String email = cadastrar();

        assertThat(login(email, "senha-errada-123")).hasStatus(401);
    }

    // ---------- cookies ----------

    @Test
    void loginGravaOsDoisCookiesComOsAtributosDoAdr() throws Exception {
        MvcTestResult resultado = login(cadastrar(), SENHA);

        assertThat(resultado).hasStatusOk();
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c)
                        .startsWith("access_token=")
                        .contains("Path=/api;", "Max-Age=900", "Secure", "HttpOnly", "SameSite=Lax"))
                .anySatisfy(c -> assertThat(c)
                        .startsWith("refresh_token=")
                        .contains("Path=/api/auth;", "Secure", "HttpOnly", "SameSite=Strict"));
        // Os tokens vão só para os cookies, nunca para o corpo
        assertThat(resultado.getResponse().getContentAsString()).doesNotContain("Token");
    }

    @Test
    void logoutApagaOsDoisCookiesComOMesmoPathERevogaORefresh() {
        Sessao sessao = entrar(cadastrar(), SENHA);

        MvcTestResult resultado = mvc.post()
                .uri("/api/auth/logout")
                .with(csrf())
                .cookie(sessao.refresh())
                .exchange();

        assertThat(resultado).hasStatus(204);
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("access_token=;").contains("Path=/api;", "Max-Age=0"))
                .anySatisfy(c -> assertThat(c).startsWith("refresh_token=;").contains("Path=/api/auth;", "Max-Age=0"));
        assertThat(refresh(sessao.refresh())).hasStatus(401);
    }

    @Test
    void refreshFuncionaMesmoComAccessTokenInvalidoNoCookie() {
        Sessao sessao = entrar(cadastrar(), SENHA);

        // O cookie access_token tem Path=/api, então também chega no refresh: precisa ser ignorado ali
        MvcTestResult resultado = mvc.post()
                .uri("/api/auth/refresh")
                .with(csrf())
                .cookie(new Cookie("access_token", "expirado-ou-lixo"), sessao.refresh())
                .exchange();

        assertThat(resultado).hasStatusOk();
        assertThat(resultado.getResponse().getCookie("access_token")).isNotNull();
        assertThat(resultado.getResponse().getCookie("refresh_token")).isNotNull();
    }

    @Test
    void refreshSemCookieRecebe401() {
        assertThat(mvc.post().uri("/api/auth/refresh").with(csrf())).hasStatus(401);
    }

    // ---------- situação do usuário ----------

    @Test
    void pendenteVeAPropriaSituacaoMasNaoAcessaORestoDaApi() {
        Sessao pendente = entrar(cadastrar(), SENHA);

        assertThat(mvc.get().uri("/api/auth/me").cookie(pendente.access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("PENDENTE");
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(pendente.access()))
                .hasStatus(403);
    }

    @Test
    void depoisDeAprovadoOUsuarioPassaPelaSegurancaSemPrecisarEntrarDeNovo() {
        String email = cadastrar();
        Sessao usuario = entrar(email, SENHA);

        assertThat(mvc.post()
                        .uri("/api/admin/usuarios/{id}/aprovar", idDe(email))
                        .with(csrf())
                        .cookie(sessaoAdmin().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("APROVADO");

        // A situação vem do banco a cada requisição: o mesmo token já vale como APROVADO.
        // Passou pela segurança, então a rota inexistente responde 404, não 403.
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(usuario.access())).hasStatus(404);
    }

    @Test
    void recusadoPodeSolicitarAcessoNovamente() {
        String email = cadastrar();
        Sessao usuario = entrar(email, SENHA);
        mvc.post()
                .uri("/api/admin/usuarios/{id}/recusar", idDe(email))
                .with(csrf())
                .cookie(sessaoAdmin().access())
                .exchange();

        assertThat(mvc.post().uri("/api/auth/solicitar-acesso").with(csrf()).cookie(usuario.access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("PENDENTE");
    }

    @Test
    void bloquearDerrubaASessaoNaHoraEOLoginRecebe403() {
        String email = cadastrar();
        Sessao usuario = entrar(email, SENHA);

        mvc.post()
                .uri("/api/admin/usuarios/{id}/bloquear", idDe(email))
                .with(csrf())
                .cookie(sessaoAdmin().access())
                .exchange();

        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.access())).hasStatus(401);
        assertThat(login(email, SENHA))
                .hasStatus(403)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Acesso bloqueado");
    }

    // ---------- senha temporária ----------

    @Test
    void comSenhaTemporariaSoMeTrocarSenhaELogoutFuncionam() {
        String email = criarAdminComSenhaTemporaria();
        Sessao temporaria = entrar(email, SENHA);

        assertThat(mvc.get().uri("/api/auth/me").cookie(temporaria.access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.senhaTemporaria")
                .isEqualTo(true);
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(temporaria.access()))
                .hasStatus(403);

        MvcTestResult troca = trocarSenha(temporaria.access(), SENHA, NOVA_SENHA);
        assertThat(troca).hasStatusOk();
        Sessao nova = sessaoDe(troca);

        // Trocar a senha incrementa o versaoToken: o token antigo morre, o novo libera o acesso
        assertThat(mvc.get().uri("/api/auth/me").cookie(temporaria.access())).hasStatus(401);
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(nova.access())).hasStatusOk();
    }

    // ---------- admin e isolamento ----------

    @Test
    void usuarioComumNaoAcessaRotasDeAdmin() {
        Sessao usuario = sessaoAprovada();

        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(usuario.access()))
                .hasStatus(403);
        assertThat(mvc.post()
                        .uri("/api/admin/usuarios/{id}/aprovar", UUID.randomUUID())
                        .with(csrf())
                        .cookie(usuario.access()))
                .hasStatus(403);
    }

    @Test
    void adminListaUsuariosFiltrandoPorSituacao() {
        String email = cadastrar();

        assertThat(mvc.get()
                        .uri("/api/admin/usuarios?situacao=PENDENTE")
                        .cookie(sessaoAdmin().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].email")
                .asArray()
                .contains(email);
    }

    @Test
    void adminRecebe404AoAgirSobreUsuarioInexistente() {
        assertThat(mvc.post()
                        .uri("/api/admin/usuarios/{id}/aprovar", UUID.randomUUID())
                        .with(csrf())
                        .cookie(sessaoAdmin().access()))
                .hasStatus(404);
    }

    @Test
    void meDevolveSoOProprioUsuario() {
        String emailA = cadastrar();
        String emailB = cadastrar();
        Sessao a = entrar(emailA, SENHA);
        Sessao b = entrar(emailB, SENHA);

        assertThat(mvc.get().uri("/api/auth/me").cookie(a.access()))
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(emailA);
        assertThat(mvc.get().uri("/api/auth/me").cookie(b.access()))
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(emailB);
    }

    @Test
    void cadastroNuncaCriaAdminENasceSemSessao() {
        MvcTestResult resultado = mvc.post()
                .uri("/api/auth/cadastro")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cadastroJson(email()))
                .exchange();

        assertThat(resultado)
                .hasStatus(201)
                .bodyJson()
                .extractingPath("$.papel")
                .isEqualTo("USUARIO");
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    // ---------- auxiliares ----------

    private record Sessao(Cookie access, Cookie refresh) {}

    private static String email() {
        return "u-" + UUID.randomUUID() + "@teste.local";
    }

    private static String json(String email, String senha) {
        return "{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha);
    }

    private static String cadastroJson(String email) {
        return "{\"nome\":\"Pessoa Teste\",\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, SENHA);
    }

    /** Cadastra pela API (nasce PENDENTE) e devolve o e-mail. */
    private String cadastrar() {
        String email = email();
        assertThat(mvc.post()
                        .uri("/api/auth/cadastro")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cadastroJson(email)))
                .hasStatus(201);
        return email;
    }

    private MvcTestResult login(String email, String senha) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(email, senha))
                .exchange();
    }

    private Sessao entrar(String email, String senha) {
        MvcTestResult resultado = login(email, senha);
        assertThat(resultado).hasStatusOk();
        return sessaoDe(resultado);
    }

    private MvcTestResult refresh(Cookie refreshToken) {
        return mvc.post()
                .uri("/api/auth/refresh")
                .with(csrf())
                .cookie(refreshToken)
                .exchange();
    }

    private MvcTestResult trocarSenha(Cookie access, String atual, String nova) {
        return mvc.post()
                .uri("/api/auth/trocar-senha")
                .with(csrf())
                .cookie(access)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"%s\",\"novaSenha\":\"%s\"}".formatted(atual, nova))
                .exchange();
    }

    private static Sessao sessaoDe(MvcTestResult resultado) {
        Cookie access = resultado.getResponse().getCookie("access_token");
        Cookie refresh = resultado.getResponse().getCookie("refresh_token");
        assertThat(access).isNotNull();
        assertThat(refresh).isNotNull();
        // O MockMvc não aplica o Path; basta reenviar nome e valor
        return new Sessao(
                new Cookie("access_token", access.getValue()), new Cookie("refresh_token", refresh.getValue()));
    }

    private UUID idDe(String email) {
        return usuarioRepository.buscarPorEmail(email).orElseThrow().getId();
    }

    /**
     * Um ADMIN extra, como o da inicialização: APROVADO e com senha temporária. Criado direto no
     * repositório para não depender da senha do ADMIN inicial, que outros testes podem ter trocado.
     */
    private String criarAdminComSenhaTemporaria() {
        String email = email();
        usuarioRepository.salvar(Usuario.criarAdminInicial(email, codificadorSenha.codificar(SENHA), clock));
        return email;
    }

    /** Sessão de um ADMIN novo, já com a senha temporária trocada. */
    private Sessao sessaoAdmin() {
        String email = criarAdminComSenhaTemporaria();
        Sessao temporaria = entrar(email, SENHA);
        MvcTestResult troca = trocarSenha(temporaria.access(), SENHA, NOVA_SENHA);
        assertThat(troca).hasStatusOk();
        return sessaoDe(troca);
    }

    /** Usuário comum já aprovado por um ADMIN. */
    private Sessao sessaoAprovada() {
        String email = cadastrar();
        mvc.post()
                .uri("/api/admin/usuarios/{id}/aprovar", idDe(email))
                .with(csrf())
                .cookie(sessaoAdmin().access())
                .exchange();
        return entrar(email, SENHA);
    }
}
