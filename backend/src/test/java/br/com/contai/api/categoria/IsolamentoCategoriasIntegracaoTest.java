package br.com.contai.api.categoria;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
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
 * Isolamento entre usuários (ADR 0010, issues #124 e #126): o usuário A não vê, renomeia, arquiva, desarquiva,
 * exclui nem usa em lançamento categoria do B, e os totais de A não somam lançamentos de B. A resposta é sempre 404, como se a categoria não existisse, e a do B fica como estava.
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

    @Autowired
    Calendario calendario;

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

    // ---------- categoria no lançamento, totais e exclusão (#126) ----------

    @Test
    void aNaoLancaNemEditaComCategoriaDoB() {
        LocalDate hoje = calendario.hoje();
        UUID daB = api.categoria(b, "Pets", "DESPESA");
        UUID contaDeA = api.conta(a, "100.00");
        UUID despesaDeA = api.lancamento(a, contaDeA, "DESPESA", "-10.00", hoje, null);

        naoEncontrado(api.criarLancamento(a, contaDeA, "DESPESA", "-10.00", hoje, "Invasão", daB));
        naoEncontrado(api.editarLancamento(a, despesaDeA, "-10.00", hoje, daB));

        assertThat(api.listarLancamentos(a, contaDeA, YearMonth.from(hoje)))
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'DESPESA')].categoria")
                .asArray()
                .containsExactly((Object) null);
    }

    @Test
    void aNaoTrocaACategoriaDeLancamentoDoB() {
        UUID petsDeB = api.categoria(b, "Pets", "DESPESA");
        UUID contaDeB = api.conta(b, "100.00");
        UUID despesaDeB = api.lancamento(b, contaDeB, "DESPESA", "-10.00", calendario.hoje(), petsDeB);
        UUID categoriaDeA = api.categoria(a, "Viagem", "DESPESA");

        naoEncontrado(api.trocarCategoria(a, despesaDeB, categoriaDeA));
        naoEncontrado(api.trocarCategoria(a, despesaDeB, (UUID) null));

        assertThat(api.listarLancamentos(b, contaDeB, YearMonth.from(calendario.hoje())))
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'DESPESA')].categoria.id")
                .asArray()
                .containsExactly(petsDeB.toString());
    }

    @Test
    void aNaoTrocaParaCategoriaDoB() {
        LocalDate hoje = calendario.hoje();
        UUID daB = api.categoria(b, "Pets", "DESPESA");
        UUID contaDeA = api.conta(a, "100.00");
        UUID despesaDeA = api.lancamento(a, contaDeA, "DESPESA", "-10.00", hoje, null);

        naoEncontrado(api.trocarCategoria(a, despesaDeA, daB));

        assertThat(api.listarLancamentos(a, contaDeA, YearMonth.from(hoje)))
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'DESPESA')].categoria")
                .asArray()
                .containsExactly((Object) null);
    }

    @Test
    void aNaoExcluiCategoriaDoB() {
        UUID daB = api.categoria(b, "Pets", "DESPESA");

        naoEncontrado(api.excluirCategoria(a, daB));

        assertThat(api.listarCategorias(b))
                .bodyJson()
                .extractingPath(comId(daB))
                .asArray()
                .hasSize(1);
    }

    @Test
    void totaisDeANaoSomamLancamentosDeB() {
        LocalDate hoje = calendario.hoje();
        UUID contaDeB = api.conta(b, "1000.00");
        api.lancamento(b, contaDeB, "DESPESA", "-70.00", hoje, null);

        assertThat(api.totaisDoMes(a, YearMonth.from(hoje)))
                .hasStatusOk()
                .bodyJson()
                .isEqualTo("[]");
    }
}
