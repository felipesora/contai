package br.com.contai.infra.usuario.config;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.Sessao;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.CategoriasIniciais;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * O primeiro ADMIN criado pelo AdminInicialRunner na subida, com o ADMIN_EMAIL e a senha do
 * application-test.properties (ADR 0018, issue #63). Os casos em que a aplicação não deve subir
 * ficam no AdminInicialFalhaNaSubidaTest.
 *
 * <p>Mesma configuração do AuthIntegracaoTest, para reaproveitar o contexto e o banco. Nenhum teste
 * pode trocar a senha desse ADMIN: os outros criam ADMINs próprios pelo SessoesDeTeste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AdminInicialIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    @Autowired
    CategoriaRepository categoriaRepository;

    @Value("${contai.admin.email}")
    String adminEmail;

    @Value("${contai.admin.senha-inicial}")
    String adminSenhaInicial;

    SessoesDeTeste sessoes;

    @BeforeEach
    void criarSessoes() {
        sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
    }

    @Test
    void criadoNaSubidaComoAdminAprovadoESenhaTemporaria() {
        Sessao sessao = sessoes.entrar(adminEmail, adminSenhaInicial);

        var me = assertThat(mvc.get().uri("/api/auth/me").cookie(sessao.access()))
                .hasStatusOk()
                .bodyJson();
        me.extractingPath("$.papel").isEqualTo("ADMIN");
        me.extractingPath("$.situacao").isEqualTo("APROVADO");
        me.extractingPath("$.senhaTemporaria").isEqualTo(true);

        // Até trocar a senha, nem as rotas de admin funcionam
        assertThat(mvc.get().uri("/api/admin/usuarios").cookie(sessao.access())).hasStatus(403);
    }

    /**
     * O primeiro ADMIN nasce aprovado e não passa pela aprovação, então recebe a lista na criação (ADR 0024).
     * Lido pelo repositório, e não por GET /api/categorias: com a senha temporária a rota responde 403, e nenhum
     * teste pode trocar a senha deste ADMIN.
     */
    @Test
    void criadoNaSubidaComAListaInicialDeCategorias() {
        UUID admin = usuarioRepository.buscarPorEmail(adminEmail).orElseThrow().getId();

        List<Categoria> categorias = categoriaRepository.listarAtivas(admin);

        assertThat(categorias)
                .filteredOn(c -> c.getTipo() == TipoCategoria.DESPESA)
                .extracting(Categoria::getNome)
                .containsExactlyInAnyOrderElementsOf(CategoriasIniciais.NOMES.get(TipoCategoria.DESPESA));
        assertThat(categorias)
                .filteredOn(c -> c.getTipo() == TipoCategoria.RECEITA)
                .extracting(Categoria::getNome)
                .containsExactlyInAnyOrderElementsOf(CategoriasIniciais.NOMES.get(TipoCategoria.RECEITA));
    }

    @Test
    void cadastroComOEmailDoAdminNaoViraAdmin() {
        assertThat(sessoes.cadastro(adminEmail.toUpperCase(), SessoesDeTeste.SENHA))
                .hasStatus(422)
                .bodyJson()
                .extractingPath("$.mensagem")
                .isEqualTo("Já existe uma conta com este e-mail.");

        assertThat(usuarioRepository.buscarPorEmail(adminEmail).orElseThrow().getPapel())
                .isEqualTo(Papel.ADMIN);
    }
}
