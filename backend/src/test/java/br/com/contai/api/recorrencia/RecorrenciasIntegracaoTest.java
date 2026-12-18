package br.com.contai.api.recorrencia;

import static br.com.contai.api.support.ApiFinanceira.ler;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.SessoesDeTeste;
import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Cadastro de recorrências com o filtro de segurança real (issue #152, ADR 0026). Mesma configuração dos outros
 * testes de integração, então o Spring reaproveita o contexto e o banco. O relógio é o real: o mês atual vem do
 * {@link Calendario}, e não de uma data fixa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class RecorrenciasIntegracaoTest {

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

    @Autowired
    JdbcTemplate jdbc;

    ApiFinanceira api;
    UsuarioLogado usuario;
    YearMonth mesAtual;
    UUID conta;
    UUID salario;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        usuario = sessoes.usuarioAprovado();
        mesAtual = YearMonth.from(calendario.hoje());
        conta = api.conta(usuario, "100.00");
        // Da lista inicial da ADR 0024, que todo usuário aprovado recebe
        salario = api.categoriaChamada(usuario, "Salário", "RECEITA");
    }

    private static void regraDeNegocio(MvcTestResult resultado, String mensagem) {
        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo(mensagem);
    }

    /** A API só cria a partir do mês atual; aqui a recorrência passa a ter começado e acabado no passado. */
    private void encerrarNoPassado(UUID recorrenciaId) {
        jdbc.update(
                "UPDATE recorrencia SET inicio = ?, fim = ? WHERE id = ?",
                mesAtual.minusMonths(6).atDay(1),
                mesAtual.minusMonths(1).atDay(1),
                recorrenciaId);
    }

    // ---------- criar ----------

    @Test
    void criaSalarioNoQuintoDiaUtil() {
        MvcTestResult criada = api.criarSalario(usuario, conta, salario, mesAtual.plusMonths(1));

        assertThat(criada).hasStatus(201);
        var json = assertThat(criada).bodyJson();
        json.extractingPath("$.nome").isEqualTo("Salário");
        json.extractingPath("$.tipo").isEqualTo("RECEITA");
        json.extractingPath("$.valor").isEqualTo("4000.00");
        json.extractingPath("$.frequencia").isEqualTo("MENSAL");
        json.extractingPath("$.mesDoAno").isNull();
        json.extractingPath("$.regra.tipo").isEqualTo("DIA_UTIL");
        json.extractingPath("$.regra.numero").isEqualTo(5);
        json.extractingPath("$.conta.id").isEqualTo(conta.toString());
        json.extractingPath("$.conta.arquivada").isEqualTo(false);
        json.extractingPath("$.categoria.id").isEqualTo(salario.toString());
        json.extractingPath("$.categoria.nome").isEqualTo("Salário");
        json.extractingPath("$.inicio").isEqualTo(mesAtual.plusMonths(1).toString());
        json.extractingPath("$.fim").isNull();
        json.extractingPath("$.encerrada").isEqualTo(false);
    }

    @Test
    void criaIpvaAnualSemCategoriaComFim() {
        MvcTestResult criada = api.criarRecorrencia(usuario, """
                {"nome":"IPVA","tipo":"DESPESA","valor":"-1800.00","contaId":"%s",
                 "frequencia":"ANUAL","mesDoAno":3,"regra":{"tipo":"DIA_FIXO","numero":20},
                 "inicio":"%s","fim":"%s"}""".formatted(conta, mesAtual, mesAtual.plusYears(3)));

        assertThat(criada).hasStatus(201);
        var json = assertThat(criada).bodyJson();
        json.extractingPath("$.valor").isEqualTo("-1800.00");
        json.extractingPath("$.frequencia").isEqualTo("ANUAL");
        json.extractingPath("$.mesDoAno").isEqualTo(3);
        json.extractingPath("$.regra.numero").isEqualTo(20);
        json.extractingPath("$.categoria").isNull();
        json.extractingPath("$.fim").isEqualTo(mesAtual.plusYears(3).toString());
    }

    @Test
    void recusaInicioNoMesPassado() {
        regraDeNegocio(
                api.criarSalario(usuario, conta, salario, mesAtual.minusMonths(1)),
                "O início deve ser o mês atual ou um mês futuro.");
    }

    @Test
    void recusaValorComSinalErrado() {
        assertThat(api.criarRecorrencia(usuario, """
                        {"nome":"Salário","tipo":"RECEITA","valor":"-4000.00","contaId":"%s",
                         "frequencia":"MENSAL","regra":{"tipo":"DIA_UTIL","numero":5},"inicio":"%s"}""".formatted(conta, mesAtual)))
                .hasStatus(422);
    }

    @Test
    void recusaMensalComMesDoAnoEAnualSemMes() {
        regraDeNegocio(
                api.criarRecorrencia(usuario, """
                        {"nome":"Aluguel","tipo":"DESPESA","valor":"-1500.00","contaId":"%s",
                         "frequencia":"MENSAL","mesDoAno":3,"regra":{"tipo":"DIA_FIXO","numero":10},"inicio":"%s"}""".formatted(conta, mesAtual)),
                "A recorrência mensal não tem mês do ano.");
        assertThat(api.criarRecorrencia(usuario, """
                        {"nome":"IPVA","tipo":"DESPESA","valor":"-1800.00","contaId":"%s",
                         "frequencia":"ANUAL","regra":{"tipo":"DIA_FIXO","numero":20},"inicio":"%s"}""".formatted(conta, mesAtual)))
                .hasStatus(422);
    }

    @Test
    void recusaRegraForaDoLimite() {
        regraDeNegocio(api.criarRecorrencia(usuario, """
                        {"nome":"Salário","tipo":"RECEITA","valor":"4000.00","contaId":"%s",
                         "frequencia":"MENSAL","regra":{"tipo":"DIA_UTIL","numero":16},"inicio":"%s"}""".formatted(conta, mesAtual)), "O dia útil deve ser de 1 a 15.");
    }

    @Test
    void semNomeOuComInicioMalFormatadoE400() {
        assertThat(api.criarRecorrencia(usuario, """
                        {"nome":"","tipo":"RECEITA","valor":"4000.00","contaId":"%s",
                         "frequencia":"MENSAL","regra":{"tipo":"DIA_UTIL","numero":5},"inicio":"%s"}""".formatted(conta, mesAtual)))
                .hasStatus(400);
        assertThat(api.criarRecorrencia(usuario, """
                        {"nome":"Salário","tipo":"RECEITA","valor":"4000.00","contaId":"%s",
                         "frequencia":"MENSAL","regra":{"tipo":"DIA_UTIL","numero":5},"inicio":"01/2027"}""".formatted(conta))).hasStatus(400);
    }

    @Test
    void recusaContaArquivada() {
        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);

        assertThat(api.criarSalario(usuario, conta, salario, mesAtual)).hasStatus(422);
    }

    // ---------- listar ----------

    @Test
    void listaAsNaoEncerradasPorNomeEAsEncerradasAParte() {
        UUID internet = recorrencia("Internet");
        UUID aluguel = recorrencia("Aluguel");
        UUID academia = recorrencia("Academia");
        encerrarNoPassado(academia);

        assertThat(api.listarRecorrencias(usuario))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[*].id")
                .asArray()
                .containsExactly(aluguel.toString(), internet.toString());
        var encerradas = assertThat(api.listarRecorrenciasEncerradas(usuario))
                .hasStatusOk()
                .bodyJson();
        encerradas.extractingPath("$[*].id").asArray().containsExactly(academia.toString());
        encerradas.extractingPath("$[0].encerrada").isEqualTo(true);
    }

    // ---------- editar ----------

    @Test
    void editaEIgnoraOsCamposFixos() {
        UUID recorrencia = api.salario(usuario, conta, salario, mesAtual);

        MvcTestResult editada =
                api.editarRecorrencia(usuario, recorrencia, """
                {"nome":"Salário novo","valor":"4500.00","contaId":"%s","categoriaId":null,
                 "regra":{"tipo":"ULTIMO_DIA"},
                 "tipo":"DESPESA","frequencia":"ANUAL","mesDoAno":5,"inicio":"%s"}""".formatted(conta, mesAtual.plusYears(1)));

        assertThat(editada).hasStatusOk();
        var json = assertThat(editada).bodyJson();
        json.extractingPath("$.nome").isEqualTo("Salário novo");
        json.extractingPath("$.valor").isEqualTo("4500.00");
        json.extractingPath("$.categoria").isNull();
        json.extractingPath("$.regra.tipo").isEqualTo("ULTIMO_DIA");
        json.extractingPath("$.regra.numero").isNull();
        json.extractingPath("$.tipo").isEqualTo("RECEITA");
        json.extractingPath("$.frequencia").isEqualTo("MENSAL");
        json.extractingPath("$.mesDoAno").isNull();
        json.extractingPath("$.inicio").isEqualTo(mesAtual.toString());
    }

    @Test
    void editarMantendoContaECategoriaArquivadasFunciona() {
        UUID recorrencia = api.salario(usuario, conta, salario, mesAtual);
        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);
        assertThat(api.arquivarCategoria(usuario, salario)).hasStatus(204);

        MvcTestResult editada = api.editarSalario(usuario, recorrencia, conta, salario);

        assertThat(editada).hasStatusOk();
        assertThat(editada).bodyJson().extractingPath("$.conta.arquivada").isEqualTo(true);
        assertThat(editada).bodyJson().extractingPath("$.valor").isEqualTo("4500.00");
    }

    @Test
    void trocarParaOutraCategoriaArquivadaE422() {
        UUID recorrencia = api.salario(usuario, conta, null, mesAtual);
        assertThat(api.arquivarCategoria(usuario, salario)).hasStatus(204);

        assertThat(api.editarSalario(usuario, recorrencia, conta, salario)).hasStatus(422);
    }

    @Test
    void editarEncerradaE422ENaoMuda() {
        UUID recorrencia = api.salario(usuario, conta, salario, mesAtual);
        encerrarNoPassado(recorrencia);

        regraDeNegocio(
                api.editarSalario(usuario, recorrencia, conta, salario),
                "A recorrência está encerrada e não pode ser editada.");
        assertThat(api.listarRecorrenciasEncerradas(usuario))
                .bodyJson()
                .extractingPath("$[0].valor")
                .isEqualTo("4000.00");
    }

    @Test
    void editarRecorrenciaInexistenteE404() {
        assertThat(api.editarSalario(usuario, UUID.randomUUID(), conta, salario))
                .hasStatus(404);
    }

    // ---------- conta e categoria em uso ----------

    @Test
    void excluirContaUsadaPorRecorrenciaE422MesmoSemLancamentos() {
        api.salario(usuario, conta, null, mesAtual);

        regraDeNegocio(
                api.excluirConta(usuario, conta),
                "A conta é usada por uma recorrência e não pode ser excluída: arquive a conta.");
        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);
    }

    @Test
    void excluirCategoriaUsadaPorRecorrenciaE422() {
        api.salario(usuario, conta, salario, mesAtual);

        regraDeNegocio(
                api.excluirCategoria(usuario, salario),
                "A categoria é usada por uma recorrência. Arquive-a para tirar das opções.");
        assertThat(api.arquivarCategoria(usuario, salario)).hasStatus(204);
    }

    private UUID recorrencia(String nome) {
        MvcTestResult resultado = api.criarRecorrencia(usuario, """
                {"nome":"%s","tipo":"DESPESA","valor":"-100.00","contaId":"%s",
                 "frequencia":"MENSAL","regra":{"tipo":"DIA_FIXO","numero":10},"inicio":"%s"}""".formatted(nome, conta, mesAtual));
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }
}
