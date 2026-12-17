package br.com.contai.api.categoria;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.usuario.port.CodificadorSenha;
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
 * Isolamento entre usuários (ADR 0010, issue #124): o usuário A não vê, renomeia, arquiva nem desarquiva
 * categoria do B. A resposta é sempre 404, como se a categoria não existisse, e a do B fica como estava.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class IsolamentoCategoriasIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    ApiFinanceira api;
    UsuarioLogado a;
    UsuarioLogado b;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        a = sessoes.usuarioA();
        b = sessoes.usuarioB();
    }

    private static void naoEncontrado(MvcTestResult resultado) {
        assertThat(resultado).hasStatus(404).bodyJson().extractingPath("$.erro").isEqualTo("NAO_ENCONTRADO");
    }

    private static String comId(UUID id) {
        return "$[?(@.id == '%s')]".formatted(id);
    }

    @Test
    void aNaoVeCategoriaDoBNaLista() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");

        assertThat(api.listarCategorias(a))
                .hasStatusOk()
                .bodyJson()
                .extractingPath(comId(daB))
                .asArray()
                .isEmpty();
    }

    @Test
    void aNaoVeCategoriaArquivadaDoB() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");
        assertThat(api.arquivarCategoria(b, daB)).hasStatus(204);

        assertThat(api.listarCategoriasArquivadas(a))
                .hasStatusOk()
                .bodyJson()
                .extractingPath(comId(daB))
                .asArray()
                .isEmpty();
    }

    @Test
    void aNaoRenomeiaCategoriaDoB() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");

        naoEncontrado(api.renomearCategoria(a, daB, "Invadida"));

        assertThat(api.listarCategorias(b))
                .bodyJson()
                .extractingPath(comId(daB) + ".nome")
                .asArray()
                .containsExactly("Pets");
    }

    @Test
    void aNaoArquivaCategoriaDoB() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");

        naoEncontrado(api.arquivarCategoria(a, daB));

        assertThat(api.listarCategorias(b))
                .bodyJson()
                .extractingPath(comId(daB))
                .asArray()
                .hasSize(1);
    }

    @Test
    void aNaoDesarquivaCategoriaDoB() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");
        assertThat(api.arquivarCategoria(b, daB)).hasStatus(204);

        naoEncontrado(api.desarquivarCategoria(a, daB));

        assertThat(api.listarCategoriasArquivadas(b))
                .bodyJson()
                .extractingPath(comId(daB))
                .asArray()
                .hasSize(1);
    }

    @Test
    void oMesmoNomeDoBNaoImpedeACategoriaDeA() {
        api.categoria(b, "Pets", "DESPESA");

        assertThat(api.criarCategoria(a, "Pets", "DESPESA")).hasStatus(201);
    }

    @Test
    void idInexistenteTambemE404() {
        UUID qualquer = UUID.randomUUID();

        naoEncontrado(api.renomearCategoria(a, qualquer, "Nada"));
        naoEncontrado(api.arquivarCategoria(a, qualquer));
        naoEncontrado(api.desarquivarCategoria(a, qualquer));
    }
}
