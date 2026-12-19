package br.com.contai.api.categoria;

import static br.com.contai.api.support.ApiFinanceira.ler;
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
 * Endpoints de categorias com o filtro de segurança real (issue #124). Mesma configuração do
 * ContasELancamentosIntegracaoTest, então o Spring reaproveita o contexto e o banco.
 *
 * <p>Os nomes ficam fora da lista inicial da ADR 0024 e as listas são conferidas por id: a partir da #125, todo
 * usuário aprovado já recebe as 14 categorias iniciais.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CategoriasIntegracaoTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    CodificadorSenha codificadorSenha;

    @Autowired
    Clock clock;

    ApiFinanceira api;
    UsuarioLogado usuario;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
    }

    private static String comId(UUID id) {
        return "$[?(@.id == '%s')]".formatted(id);
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    @Test
    void fluxoCompletoCriarListarRenomearArquivarEDesarquivar() {
        MvcTestResult criada = api.criarCategoria(usuario, "  Pets ", "DESPESA");
        assertThat(criada).hasStatus(201);
        assertThat(criada).bodyJson().extractingPath("$.nome").isEqualTo("Pets");
        assertThat(criada).bodyJson().extractingPath("$.tipo").isEqualTo("DESPESA");
        assertThat(criada).bodyJson().extractingPath("$.arquivada").isEqualTo(false);
        UUID pets = UUID.fromString(ler(criada, "$.id"));

        assertThat(api.listarCategorias(usuario))
                .hasStatusOk()
                .bodyJson()
                .extractingPath(comId(pets) + ".nome")
                .asArray()
                .containsExactly("Pets");

        MvcTestResult renomeada = api.renomearCategoria(usuario, pets, "Animais");
        assertThat(renomeada).hasStatusOk();
        assertThat(renomeada).bodyJson().extractingPath("$.nome").isEqualTo("Animais");
        assertThat(renomeada).bodyJson().extractingPath("$.tipo").isEqualTo("DESPESA");

        assertThat(api.arquivarCategoria(usuario, pets)).hasStatus(204);
        assertThat(api.listarCategorias(usuario))
                .bodyJson()
                .extractingPath(comId(pets))
                .asArray()
                .isEmpty();
        assertThat(api.listarCategoriasArquivadas(usuario))
                .hasStatusOk()
                .bodyJson()
                .extractingPath(comId(pets) + ".arquivada")
                .asArray()
                .containsExactly(true);

        assertThat(api.desarquivarCategoria(usuario, pets)).hasStatus(204);
        assertThat(api.listarCategoriasArquivadas(usuario))
                .bodyJson()
                .extractingPath(comId(pets))
                .asArray()
                .isEmpty();
        assertThat(api.listarCategorias(usuario))
                .bodyJson()
                .extractingPath(comId(pets) + ".nome")
                .asArray()
                .containsExactly("Animais");
    }

    @Test
    void listaAtivasEmOrdemDeTipoENome() {
        UUID viagens = api.categoria(usuario, "Viagens", "DESPESA");
        UUID bonus = api.categoria(usuario, "Bônus", "RECEITA");
        UUID academia = api.categoria(usuario, "Academia", "DESPESA");

        String corpo = ApiFinanceira.corpo(api.listarCategorias(usuario));

        assertThat(corpo.indexOf(academia.toString()))
                .isLessThan(corpo.indexOf(viagens.toString()))
                .isGreaterThanOrEqualTo(0);
        assertThat(corpo.indexOf(viagens.toString())).isLessThan(corpo.indexOf(bonus.toString()));
    }

    @Test
    void nomeRepetidoNoMesmoTipoE422() {
        api.categoria(usuario, "Pets", "DESPESA");

        regraDeNegocio(
                api.criarCategoria(usuario, "pets", "DESPESA"), "Já existe uma categoria de despesa com esse nome.");
    }

    @Test
    void nomeRepetidoDeUmaArquivadaE422ComOAviso() {
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");
        assertThat(api.arquivarCategoria(usuario, pets)).hasStatus(204);

        regraDeNegocio(
                api.criarCategoria(usuario, "Pets", "DESPESA"),
                "Já existe uma categoria de despesa arquivada com esse nome. Desarquive-a para usar de novo.");
    }

    @Test
    void mesmoNomeEmTiposDiferentesEAceito() {
        api.categoria(usuario, "Viagens", "DESPESA");

        MvcTestResult receita = api.criarCategoria(usuario, "Viagens", "RECEITA");

        assertThat(receita).hasStatus(201);
        assertThat(receita).bodyJson().extractingPath("$.tipo").isEqualTo("RECEITA");
    }

    @Test
    void renomearMudandoSoAsMaiusculasFunciona() {
        UUID pets = api.categoria(usuario, "pets", "DESPESA");

        assertThat(api.renomearCategoria(usuario, pets, "Pets"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.nome")
                .isEqualTo("Pets");
    }

    @Test
    void renomearParaONomeDeOutraE422() {
        api.categoria(usuario, "Animais", "DESPESA");
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");

        regraDeNegocio(
                api.renomearCategoria(usuario, pets, "ANIMAIS"), "Já existe uma categoria de despesa com esse nome.");
    }

    @Test
    void renomearArquivadaE422() {
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");
        assertThat(api.arquivarCategoria(usuario, pets)).hasStatus(204);

        regraDeNegocio(
                api.renomearCategoria(usuario, pets, "Animais"),
                "A categoria está arquivada. Desarquive para renomear.");
    }

    @Test
    void desarquivarCategoriaAtivaE422() {
        UUID pets = api.categoria(usuario, "Pets", "DESPESA");

        regraDeNegocio(api.desarquivarCategoria(usuario, pets), "A categoria já está ativa.");
    }

    @Test
    void tipoInvalidoE400() {
        // Transferência e saldo inicial nunca têm categoria (ADR 0024)
        assertThat(api.criarCategoria(usuario, "Entre contas", "TRANSFERENCIA"))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void nomeVazioE400() {
        assertThat(api.criarCategoria(usuario, "  ", "DESPESA"))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("VALIDACAO");

        UUID pets = api.categoria(usuario, "Pets", "DESPESA");
        assertThat(api.renomearCategoria(usuario, pets, "")).hasStatus(400);
    }

    @Test
    void nomeComMaisDe100CaracteresE400() {
        assertThat(api.criarCategoria(usuario, "a".repeat(101), "DESPESA")).hasStatus(400);
    }

    @Test
    void semSessaoNaoAcessa() {
        assertThat(mvc.get().uri("/api/categorias")).hasStatus(401);
    }
}
