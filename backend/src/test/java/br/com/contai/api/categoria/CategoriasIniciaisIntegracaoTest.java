package br.com.contai.api.categoria;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.categoria.model.CategoriasIniciais;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.util.List;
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
 * Lista inicial de categorias criada na aprovação (ADR 0024, issue #125), pela API e com o ADMIN real. Mesma
 * configuração dos outros testes de API, para reaproveitar o contexto e o banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CategoriasIniciaisIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    SessoesDeTeste sessoes;
    ApiFinanceira api;

    @BeforeEach
    void preparar() {
        sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
    }

    private List<String> nomes(UsuarioLogado quem, TipoCategoria tipo) {
        MvcTestResult lista = api.listarCategorias(quem);
        assertThat(lista).hasStatusOk();
        return JsonPath.read(ApiFinanceira.corpo(lista), "$[?(@.tipo == '%s')].nome".formatted(tipo));
    }

    @Test
    void pessoaCadastradaAprovadaELogadaRecebeAListaInicial() {
        UsuarioLogado pessoa = sessoes.usuarioAprovado();

        assertThat(nomes(pessoa, TipoCategoria.DESPESA))
                .containsExactlyInAnyOrderElementsOf(CategoriasIniciais.NOMES.get(TipoCategoria.DESPESA));
        assertThat(nomes(pessoa, TipoCategoria.RECEITA))
                .containsExactlyInAnyOrderElementsOf(CategoriasIniciais.NOMES.get(TipoCategoria.RECEITA));
    }

    @Test
    void bloquearEDesbloquearNaoRefazNemRepeteALista() {
        UsuarioLogado pessoa = sessoes.usuarioAprovado();
        String mercado = JsonPath.<List<String>>read(
                        ApiFinanceira.corpo(api.listarCategorias(pessoa)), "$[?(@.nome == 'Mercado')].id")
                .getFirst();
        assertThat(api.renomearCategoria(pessoa, UUID.fromString(mercado), "Supermercado"))
                .hasStatusOk();

        assertThat(sessoes.acaoAdmin("bloquear", pessoa.id())).hasStatusOk();
        assertThat(sessoes.acaoAdmin("desbloquear", pessoa.id())).hasStatusOk();
        // Bloquear derruba a sessão (ADR 0018): entra de novo
        UsuarioLogado deVolta = new UsuarioLogado(pessoa.id(), pessoa.email(), sessoes.entrar(pessoa.email()));

        List<String> despesas = nomes(deVolta, TipoCategoria.DESPESA);
        assertThat(despesas).hasSize(10).contains("Supermercado").doesNotContain("Mercado");
        assertThat(nomes(deVolta, TipoCategoria.RECEITA)).hasSize(4);
    }

    @Test
    void oAdminQueAprovaNaoRecebeAListaDeQuemAprovou() {
        UsuarioLogado admin = sessoes.admin();
        List<String> antes = nomes(admin, TipoCategoria.DESPESA);

        sessoes.usuarioAprovado();

        assertThat(nomes(admin, TipoCategoria.DESPESA)).isEqualTo(antes);
    }
}
