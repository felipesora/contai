package br.com.contai.api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Atalhos para os testes de integração entrarem na API como um usuário de verdade: cadastro, login,
 * aprovação pelo ADMIN e os cookies da sessão. Cada chamada cria usuários com e-mail único, porque o
 * banco é compartilhado entre os testes do mesmo contexto.
 *
 * <p>Uso: crie um por teste, a partir dos beans do contexto.
 *
 * <pre>{@code
 * SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
 * UsuarioLogado a = sessoes.usuarioA();
 * UsuarioLogado b = sessoes.usuarioB();
 * mvc.get().uri("/api/contas/{id}", contaDeB).cookie(a.sessao().access()) // espera 404
 * }</pre>
 *
 * <p>Não é um bean de propósito: importar uma classe a mais no contexto mudaria a chave do cache de
 * contextos do Spring e cada teste subiria outro banco.
 */
public class SessoesDeTeste {

    public static final String SENHA = "senha-de-teste-123";
    public static final String NOVA_SENHA = "senha-nova-de-teste-456";

    /** Cookies de uma sessão aberta. O MockMvc não aplica o Path; basta reenviar nome e valor. */
    public record Sessao(Cookie access, Cookie refresh) {}

    /** Um usuário que já entrou: id e e-mail para montar as requisições, sessão para autenticá-las. */
    public record UsuarioLogado(UUID id, String email, Sessao sessao) {}

    private final MockMvcTester mvc;
    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final Clock clock;

    private UsuarioLogado admin;

    public SessoesDeTeste(
            MockMvcTester mvc, UsuarioRepository usuarioRepository, CodificadorSenha codificadorSenha, Clock clock) {
        this.mvc = mvc;
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
        this.clock = clock;
    }

    // ---------- usuários prontos ----------

    /** Usuário comum aprovado, para testes de isolamento: o "dono" do recurso. */
    public UsuarioLogado usuarioA() {
        return usuarioAprovado();
    }

    /** Outro usuário comum aprovado, que não deve enxergar nada do {@link #usuarioA()}. */
    public UsuarioLogado usuarioB() {
        return usuarioAprovado();
    }

    /** Cadastra pela API, aprova com o ADMIN e entra. */
    public UsuarioLogado usuarioAprovado() {
        String email = cadastrar();
        assertThat(acaoAdmin("aprovar", idDe(email))).hasStatusOk();
        return new UsuarioLogado(idDe(email), email, entrar(email));
    }

    /** Cadastra pela API e entra: a sessão é de um usuário PENDENTE. */
    public UsuarioLogado usuarioPendente() {
        String email = cadastrar();
        return new UsuarioLogado(idDe(email), email, entrar(email));
    }

    /**
     * ADMIN com a senha temporária já trocada, criado na primeira chamada e reaproveitado nas
     * seguintes desta instância. A senha dele passa a ser {@link #NOVA_SENHA}.
     */
    public UsuarioLogado admin() {
        if (admin == null) {
            String email = criarAdminComSenhaTemporaria();
            Sessao temporaria = entrar(email);
            MvcTestResult troca = trocarSenha(temporaria.access(), SENHA, NOVA_SENHA);
            assertThat(troca).hasStatusOk();
            admin = new UsuarioLogado(idDe(email), email, sessaoDe(troca));
        }
        return admin;
    }

    /**
     * Um ADMIN extra, como o da inicialização: APROVADO e com senha temporária ({@link #SENHA}).
     * Criado direto no repositório para não depender da senha do ADMIN inicial.
     */
    public String criarAdminComSenhaTemporaria() {
        String email = emailUnico();
        usuarioRepository.salvar(Usuario.criarAdminInicial(email, codificadorSenha.codificar(SENHA), clock));
        return email;
    }

    // ---------- chamadas à API ----------

    /** Cadastra pela API com {@link #SENHA} (nasce PENDENTE) e devolve o e-mail. */
    public String cadastrar() {
        String email = emailUnico();
        assertThat(cadastro(email, SENHA)).hasStatus(201);
        return email;
    }

    public MvcTestResult cadastro(String email, String senha) {
        return mvc.post()
                .uri("/api/auth/cadastro")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Pessoa Teste\",\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha))
                .exchange();
    }

    public MvcTestResult login(String email, String senha) {
        return mvc.post()
                .uri("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"senha\":\"%s\"}".formatted(email, senha))
                .exchange();
    }

    /** Login com {@link #SENHA} que precisa dar certo. */
    public Sessao entrar(String email) {
        return entrar(email, SENHA);
    }

    public Sessao entrar(String email, String senha) {
        MvcTestResult resultado = login(email, senha);
        assertThat(resultado).hasStatusOk();
        return sessaoDe(resultado);
    }

    public MvcTestResult refresh(Cookie refreshToken) {
        return mvc.post()
                .uri("/api/auth/refresh")
                .with(csrf())
                .cookie(refreshToken)
                .exchange();
    }

    public MvcTestResult logout(Sessao sessao) {
        return mvc.post()
                .uri("/api/auth/logout")
                .with(csrf())
                .cookie(sessao.access(), sessao.refresh())
                .exchange();
    }

    public MvcTestResult trocarSenha(Cookie access, String atual, String nova) {
        return mvc.post()
                .uri("/api/auth/trocar-senha")
                .with(csrf())
                .cookie(access)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"%s\",\"novaSenha\":\"%s\"}".formatted(atual, nova))
                .exchange();
    }

    /** {@code POST /api/admin/usuarios/{id}/<acao>} com a sessão do {@link #admin()}. */
    public MvcTestResult acaoAdmin(String acao, UUID id) {
        return mvc.post()
                .uri("/api/admin/usuarios/{id}/" + acao, id)
                .with(csrf())
                .cookie(admin().sessao().access())
                .exchange();
    }

    // ---------- utilitários ----------

    public static String emailUnico() {
        return "u-" + UUID.randomUUID() + "@teste.local";
    }

    public UUID idDe(String email) {
        return usuarioRepository.buscarPorEmail(email).orElseThrow().getId();
    }

    /** A senha devolvida por {@code POST /api/admin/usuarios/{id}/senha-temporaria}. */
    public static String senhaTemporariaDe(MvcTestResult resultado) {
        String corpo = new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        String senha = JsonPath.read(corpo, "$.senha");
        assertThat(senha).isNotBlank();
        return senha;
    }

    public static Sessao sessaoDe(MvcTestResult resultado) {
        Cookie access = resultado.getResponse().getCookie("access_token");
        Cookie refresh = resultado.getResponse().getCookie("refresh_token");
        assertThat(access).isNotNull();
        assertThat(refresh).isNotNull();
        return new Sessao(
                new Cookie("access_token", access.getValue()), new Cookie("refresh_token", refresh.getValue()));
    }
}
