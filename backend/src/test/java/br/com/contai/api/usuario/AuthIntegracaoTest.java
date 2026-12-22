package br.com.contai.api.usuario;

import static br.com.contai.api.support.SessoesDeTeste.NOVA_SENHA;
import static br.com.contai.api.support.SessoesDeTeste.SENHA;
import static br.com.contai.api.support.SessoesDeTeste.emailUnico;
import static br.com.contai.api.support.SessoesDeTeste.sessaoDe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.Sessao;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
 * Fluxos de autenticação e autorização pela API, com o filtro de segurança real (ADR 0018, issue #63).
 * Os casos que dependem de o tempo passar (travamento expirando, reuso de refresh depois de 30 s)
 * ficam no AuthTempoIntegracaoTest, que tem um relógio ajustável.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthIntegracaoTest {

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
                        .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(emailUnico(), SENHA)))
                .hasStatus(403)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("ACESSO_NEGADO");
    }

    // ---------- cadastro ----------

    @Test
    void cadastroNuncaCriaAdminNasceSemSessaoEPendente() {
        MvcTestResult resultado = sessoes.cadastro(emailUnico(), SENHA);

        assertThat(resultado).hasStatus(201);
        assertThat(resultado).bodyJson().extractingPath("$.papel").isEqualTo("USUARIO");
        assertThat(resultado).bodyJson().extractingPath("$.situacao").isEqualTo("PENDENTE");
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    @Test
    void emailRepetidoComMaiusculasDiferentesERecusado() {
        String email = sessoes.cadastrar();

        assertThat(sessoes.cadastro(email.toUpperCase(), SENHA))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Já existe uma conta com este e-mail.");
    }

    /*
     * A issue #63 pede 400 para a senha fora do tamanho, mas a regra mora no domínio (RegrasSenha) e
     * sai como RegraDeNegocioException, que o GlobalExceptionHandler responde com 422. O limite de
     * 72 é em bytes, coisa que o @Size da validação de entrada não consegue expressar.
     */
    @Test
    void senhaComMenosDe8CaracteresERecusada() {
        assertThat(sessoes.cadastro(emailUnico(), "abc1234"))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("A senha precisa ter no mínimo 8 caracteres.");
    }

    @Test
    void senhaComMaisDe72BytesERecusadaMesmoComPoucosCaracteres() {
        // "á" ocupa 2 bytes em UTF-8: 37 caracteres, 74 bytes
        assertThat(sessoes.cadastro(emailUnico(), "á".repeat(37)))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("A senha pode ter no máximo 72 bytes. Use uma senha mais curta.");
    }

    @Test
    void senhaComExatamente72BytesEAceita() {
        assertThat(sessoes.cadastro(emailUnico(), "áé".repeat(18))).hasStatus(201);
    }

    @Test
    void senhaMuitoComumERecusadaNoCadastroENaTroca() {
        String mensagem = "Essa senha é muito comum e fácil de adivinhar. Escolha outra.";

        assertThat(sessoes.cadastro(emailUnico(), "SENHA123"))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo(mensagem);

        UsuarioLogado usuario = sessoes.usuarioPendente();
        assertThat(sessoes.trocarSenha(usuario.sessao().access(), SENHA, "99999999"))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo(mensagem);
        assertThat(sessoes.login(usuario.email(), SENHA)).hasStatusOk();
    }

    // ---------- login ----------

    /* Contas criadas antes da lista de senhas comuns: a regra só vale para senha nova (ADR 0029). */
    @Test
    void quemJaTinhaUmaSenhaHojeRecusadaContinuaEntrando() {
        String email = emailUnico();
        String senhaAntiga = "1234567890";
        assertThat(sessoes.cadastro(emailUnico(), senhaAntiga)).hasStatus(422);
        usuarioRepository.salvar(Usuario.cadastrar("Ana", email, codificadorSenha.codificar(senhaAntiga), clock));

        assertThat(sessoes.login(email, senhaAntiga)).hasStatusOk();
    }

    @Test
    void senhaErradaEEmailInexistenteRespondemExatamenteIgual() throws Exception {
        String email = sessoes.cadastrar();

        MvcTestResult senhaErrada = sessoes.login(email, "senha-errada-123");
        MvcTestResult emailInexistente = sessoes.login(emailUnico(), "senha-errada-123");

        assertThat(senhaErrada).hasStatus(401);
        assertThat(emailInexistente).hasStatus(401);
        // Mesmo corpo inteiro: nada na resposta revela se a conta existe
        assertThat(senhaErrada.getResponse().getContentAsString())
                .isEqualTo(emailInexistente.getResponse().getContentAsString())
                .contains("E-mail ou senha inválidos.");
    }

    @Test
    void cincoErrosTravamOLoginELiberarLoginDestrava() throws Exception {
        String email = sessoes.cadastrar();
        for (int i = 0; i < 5; i++) {
            assertThat(sessoes.login(email, "senha-errada-123")).hasStatus(401);
        }

        // Travado: nem a senha certa entra, e a resposta é a mesma de senha errada
        MvcTestResult travado = sessoes.login(email, SENHA);
        assertThat(travado).hasStatus(401);
        assertThat(travado.getResponse().getContentAsString()).contains("E-mail ou senha inválidos.");

        assertThat(sessoes.acaoAdmin("liberar-login", sessoes.idDe(email))).hasStatusOk();

        assertThat(sessoes.login(email, SENHA)).hasStatusOk();
    }

    /** O campo da lista do ADMIN que diz se o login do e-mail está travado. */
    private Boolean loginTravadoNaListaDoAdmin(String email) throws Exception {
        MvcTestResult lista = mvc.get()
                .uri("/api/admin/usuarios")
                .cookie(sessoes.admin().sessao().access())
                .exchange();
        assertThat(lista).hasStatusOk();
        List<Boolean> valores = JsonPath.read(
                lista.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$[?(@.email == '%s')].loginTravado".formatted(email));
        assertThat(valores).hasSize(1);
        return valores.getFirst();
    }

    @Test
    void listaDoAdminMostraOLoginTravadoAteSerLiberado() throws Exception {
        String email = sessoes.cadastrar();
        assertThat(loginTravadoNaListaDoAdmin(email)).isFalse();

        for (int i = 0; i < 5; i++) {
            sessoes.login(email, "senha-errada-123");
        }
        assertThat(loginTravadoNaListaDoAdmin(email)).isTrue();

        assertThat(sessoes.acaoAdmin("liberar-login", sessoes.idDe(email))).hasStatusOk();
        assertThat(loginTravadoNaListaDoAdmin(email)).isFalse();
    }

    /** O travamento só aparece para o ADMIN: o /me usa o UsuarioDto, que não tem o campo. */
    @Test
    void meNaoMostraOTravamentoNemParaQuemEstaTravado() throws Exception {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        // Travar o login não derruba a sessão já aberta
        for (int i = 0; i < 5; i++) {
            sessoes.login(usuario.email(), "senha-errada-123");
        }
        assertThat(loginTravadoNaListaDoAdmin(usuario.email())).isTrue();

        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .doesNotHavePath("$.loginTravado");
    }

    @Test
    void quatroErrosNaoTravamEUmAcertoZeraAContagem() {
        String email = sessoes.cadastrar();
        for (int i = 0; i < 4; i++) {
            sessoes.login(email, "senha-errada-123");
        }
        assertThat(sessoes.login(email, SENHA)).hasStatusOk();

        // Contador zerado: mais 4 erros ainda não travam
        for (int i = 0; i < 4; i++) {
            sessoes.login(email, "senha-errada-123");
        }
        assertThat(sessoes.login(email, SENHA)).hasStatusOk();
    }

    // ---------- cookies e sessão ----------

    @Test
    void loginGravaOsDoisCookiesComOsAtributosDoAdr() throws Exception {
        MvcTestResult resultado = sessoes.login(sessoes.cadastrar(), SENHA);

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
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());

        MvcTestResult resultado = sessoes.logout(sessao);

        assertThat(resultado).hasStatus(204);
        assertThat(resultado.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("access_token=;").contains("Path=/api;", "Max-Age=0"))
                .anySatisfy(c -> assertThat(c).startsWith("refresh_token=;").contains("Path=/api/auth;", "Max-Age=0"));
        assertThat(sessoes.refresh(sessao.refresh())).hasStatus(401);
    }

    @Test
    void refreshGiraOTokenEONovoContinuaValendo() {
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());

        MvcTestResult primeiro = sessoes.refresh(sessao.refresh());
        assertThat(primeiro).hasStatusOk();
        Sessao renovada = sessaoDe(primeiro);
        assertThat(renovada.refresh().getValue()).isNotEqualTo(sessao.refresh().getValue());

        assertThat(mvc.get().uri("/api/auth/me").cookie(renovada.access())).hasStatusOk();
        assertThat(sessoes.refresh(renovada.refresh())).hasStatusOk();
    }

    @Test
    void reusoDoRefreshDentroDe30SegundosSoResponde401SemDerrubarAFamilia() {
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());
        Sessao renovada = sessaoDe(sessoes.refresh(sessao.refresh()));

        // Outra aba renovando com o token antigo logo em seguida: recusa, mas não revoga a família
        assertThat(sessoes.refresh(sessao.refresh())).hasStatus(401);
        assertThat(sessoes.refresh(renovada.refresh())).hasStatusOk();
    }

    @Test
    void refreshFuncionaMesmoComAccessTokenInvalidoNoCookie() {
        Sessao sessao = sessoes.entrar(sessoes.cadastrar());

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
        UsuarioLogado pendente = sessoes.usuarioPendente();

        assertThat(mvc.get().uri("/api/auth/me").cookie(pendente.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("PENDENTE");
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(pendente.sessao().access()))
                .hasStatus(403);
    }

    @Test
    void recusadoVeAPropriaSituacaoMasNaoAcessaORestoDaApi() {
        UsuarioLogado usuario = sessoes.usuarioPendente();
        assertThat(sessoes.acaoAdmin("recusar", usuario.id())).hasStatusOk();

        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("RECUSADO");
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(usuario.sessao().access()))
                .hasStatus(403);
    }

    @Test
    void depoisDeAprovadoOUsuarioPassaPelaSegurancaSemPrecisarEntrarDeNovo() {
        UsuarioLogado usuario = sessoes.usuarioPendente();

        assertThat(sessoes.acaoAdmin("aprovar", usuario.id()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("APROVADO");

        // A situação vem do banco a cada requisição: o mesmo token já vale como APROVADO.
        // Passou pela segurança, então a rota inexistente responde 404, não 403.
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(usuario.sessao().access()))
                .hasStatus(404);
    }

    @Test
    void recusadoPodeSolicitarAcessoNovamente() {
        UsuarioLogado usuario = sessoes.usuarioPendente();
        sessoes.acaoAdmin("recusar", usuario.id());

        assertThat(mvc.post()
                        .uri("/api/auth/solicitar-acesso")
                        .with(csrf())
                        .cookie(usuario.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("PENDENTE");
    }

    /*
     * A issue #63 pede 403 para o BLOQUEADO com access token ainda válido. Bloquear incrementa o
     * versaoToken (ADR 0018), então o token morre e a resposta é 401, como diz o item do "ver" antigo
     * na mesma issue: a sessão deixou de existir, e é o login que responde 403 "Acesso bloqueado".
     */
    @Test
    void bloquearDerrubaASessaoNaHora() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatusOk();

        assertThat(sessoes.acaoAdmin("bloquear", usuario.id())).hasStatusOk();

        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatus(401);
        assertThat(sessoes.refresh(usuario.sessao().refresh())).hasStatus(401);
    }

    @Test
    void loginDeBloqueadoRecebe403SemCookiesEDepoisDeDesbloqueadoEntra() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        sessoes.acaoAdmin("bloquear", usuario.id());

        MvcTestResult bloqueado = sessoes.login(usuario.email(), SENHA);
        assertThat(bloqueado)
                .hasStatus(403)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Acesso bloqueado");
        assertThat(bloqueado.getResponse().getCookie("access_token")).isNull();
        assertThat(bloqueado.getResponse().getCookie("refresh_token")).isNull();

        assertThat(sessoes.acaoAdmin("desbloquear", usuario.id()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.situacao")
                .isEqualTo("APROVADO");

        Sessao nova = sessoes.entrar(usuario.email());
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(nova.access())).hasStatus(404);
    }

    @Test
    void bloqueadoErrandoASenhaNaoDescobreQueEstaBloqueado() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();
        sessoes.acaoAdmin("bloquear", usuario.id());

        assertThat(sessoes.login(usuario.email(), "senha-errada-123"))
                .hasStatus(401)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("E-mail ou senha inválidos.");
    }

    // ---------- senha temporária e versão do token ----------

    @Test
    void comSenhaTemporariaSoMeTrocarSenhaELogoutFuncionam() {
        String email = sessoes.criarAdminComSenhaTemporaria();
        Sessao temporaria = sessoes.entrar(email);

        assertThat(mvc.get().uri("/api/auth/me").cookie(temporaria.access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.senhaTemporaria")
                .isEqualTo(true);
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(temporaria.access()))
                .hasStatus(403);
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(temporaria.access()))
                .hasStatus(403);
        assertThat(sessoes.logout(temporaria)).hasStatus(204);

        Sessao outra = sessoes.entrar(email);
        MvcTestResult troca = sessoes.trocarSenha(outra.access(), SENHA, NOVA_SENHA);
        assertThat(troca).hasStatusOk();
        Sessao nova = sessaoDe(troca);

        // Trocar a senha incrementa o versaoToken: o token antigo morre, o novo libera o acesso
        assertThat(mvc.get().uri("/api/auth/me").cookie(outra.access())).hasStatus(401);
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(nova.access())).hasStatusOk();
    }

    @Test
    void trocarSenhaInvalidaOAccessTokenEORefreshAntigos() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();

        assertThat(sessoes.trocarSenha(usuario.sessao().access(), SENHA, NOVA_SENHA))
                .hasStatusOk();

        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatus(401);
        assertThat(sessoes.refresh(usuario.sessao().refresh())).hasStatus(401);
        assertThat(sessoes.login(usuario.email(), SENHA)).hasStatus(401);
        assertThat(sessoes.login(usuario.email(), NOVA_SENHA)).hasStatusOk();
    }

    // ---------- senha temporária gerada pelo ADMIN (issue #68) ----------

    @Test
    void senhaTemporariaDerrubaASessaoEObrigaATrocaNoLogin() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();

        MvcTestResult gerada = sessoes.acaoAdmin("senha-temporaria", usuario.id());
        assertThat(gerada).hasStatusOk();
        String temporaria = SessoesDeTeste.senhaTemporariaDe(gerada);

        // A senha antiga para de funcionar e a sessão aberta cai (access e refresh)
        assertThat(sessoes.login(usuario.email(), SENHA)).hasStatus(401);
        assertThat(mvc.get().uri("/api/auth/me").cookie(usuario.sessao().access()))
                .hasStatus(401);
        assertThat(sessoes.refresh(usuario.sessao().refresh())).hasStatus(401);

        // Com a temporária, só me, trocar-senha e logout funcionam
        Sessao comTemporaria = sessoes.entrar(usuario.email(), temporaria);
        assertThat(mvc.get().uri("/api/auth/me").cookie(comTemporaria.access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.senhaTemporaria")
                .isEqualTo(true);
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(comTemporaria.access()))
                .hasStatus(403);

        // Depois da troca, o acesso volta (404 = passou pela segurança e a rota não existe)
        MvcTestResult troca = sessoes.trocarSenha(comTemporaria.access(), temporaria, NOVA_SENHA);
        assertThat(troca).hasStatusOk();
        assertThat(mvc.get().uri("/api/qualquer-rota").cookie(sessaoDe(troca).access()))
                .hasStatus(404);
        assertThat(sessoes.login(usuario.email(), temporaria)).hasStatus(401);
    }

    /*
     * O Spring Security já manda Cache-Control: no-store em toda resposta. Este teste garante que a
     * senha temporária nunca fique em cache, mesmo se alguém mexer nos cabeçalhos do SecurityConfig.
     */
    @Test
    void respostaDaSenhaTemporariaNaoVaiParaOCache() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();

        MvcTestResult gerada = sessoes.acaoAdmin("senha-temporaria", usuario.id());

        assertThat(gerada).hasStatusOk();
        assertThat(gerada.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).contains("no-store");
    }

    @Test
    void adminNaoPodeGerarSenhaTemporariaParaSiMesmo() {
        UsuarioLogado admin = sessoes.admin();

        assertThat(sessoes.acaoAdmin("senha-temporaria", admin.id()))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("O administrador não pode gerar senha temporária para si mesmo.");
        // E continua com acesso e com a mesma senha
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(admin.sessao().access()))
                .hasStatusOk();
        assertThat(sessoes.login(admin.email(), NOVA_SENHA)).hasStatusOk();
    }

    /* Isolamento: o usuário A não consegue trocar a senha do usuário B por essa rota. */
    @Test
    void usuarioComumNaoGeraSenhaTemporariaDeOutroUsuario() {
        UsuarioLogado a = sessoes.usuarioA();
        UsuarioLogado b = sessoes.usuarioB();

        assertThat(mvc.post()
                        .uri("/api/admin/usuarios/{id}/senha-temporaria", b.id())
                        .with(csrf())
                        .cookie(a.sessao().access()))
                .hasStatus(403);

        // A sessão e a senha de B continuam valendo
        assertThat(mvc.get().uri("/api/auth/me").cookie(b.sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.senhaTemporaria")
                .isEqualTo(false);
        assertThat(sessoes.login(b.email(), SENHA)).hasStatusOk();
    }

    @Test
    void senhaTemporariaParaUsuarioInexistenteRecebe404() {
        assertThat(sessoes.acaoAdmin("senha-temporaria", UUID.randomUUID())).hasStatus(404);
    }

    // ---------- admin ----------

    @Test
    void usuarioComumNaoAcessaRotasDeAdmin() {
        UsuarioLogado usuario = sessoes.usuarioAprovado();

        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(usuario.sessao().access()))
                .hasStatus(403);
        assertThat(mvc.post()
                        .uri("/api/admin/usuarios/{id}/aprovar", UUID.randomUUID())
                        .with(csrf())
                        .cookie(usuario.sessao().access()))
                .hasStatus(403);
    }

    @Test
    void adminNaoPodeBloquearASiMesmo() {
        UsuarioLogado admin = sessoes.admin();

        assertThat(sessoes.acaoAdmin("bloquear", admin.id()))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("O administrador não pode bloquear a si mesmo.");
        // E continua com acesso
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(admin.sessao().access()))
                .hasStatusOk();
    }

    /*
     * Pela API, o ADMIN que tenta se recusar já está APROVADO, então a primeira regra que barra é
     * "só recusa pendente". A regra específica de "si mesmo" fica coberta no teste unitário do domínio.
     */
    @Test
    void adminNaoPodeRecusarASiMesmo() {
        UsuarioLogado admin = sessoes.admin();

        assertThat(sessoes.acaoAdmin("recusar", admin.id())).hasStatus(422);
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(admin.sessao().access()))
                .hasStatusOk();
    }

    @Test
    void adminListaUsuariosFiltrandoPorSituacao() {
        String email = sessoes.cadastrar();

        assertThat(mvc.get()
                        .uri("/api/admin/usuarios?situacao=PENDENTE")
                        .cookie(sessoes.admin().sessao().access()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].email")
                .asArray()
                .contains(email);
    }

    @Test
    void adminRecebe404AoAgirSobreUsuarioInexistente() {
        assertThat(sessoes.acaoAdmin("aprovar", UUID.randomUUID())).hasStatus(404);
    }

    // ---------- isolamento ----------

    @Test
    void usuarioAEUsuarioBVeemSoOsPropriosDados() {
        UsuarioLogado a = sessoes.usuarioA();
        UsuarioLogado b = sessoes.usuarioB();

        assertThat(a.id()).isNotEqualTo(b.id());
        assertThat(mvc.get().uri("/api/auth/me").cookie(a.sessao().access()))
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(a.email());
        assertThat(mvc.get().uri("/api/auth/me").cookie(b.sessao().access()))
                .bodyJson()
                .extractingPath("$.email")
                .isEqualTo(b.email());
    }
}
