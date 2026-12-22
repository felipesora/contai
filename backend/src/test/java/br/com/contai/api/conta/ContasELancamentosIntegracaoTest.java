package br.com.contai.api.conta;

import static br.com.contai.api.support.ApiFinanceira.ler;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.TestcontainersConfiguration;
import br.com.contai.api.support.ApiFinanceira;
import br.com.contai.api.support.ContasNoPassado;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Endpoints de contas, lançamentos e transferências com o filtro de segurança real (issue #87). Mesma
 * configuração do AuthIntegracaoTest, então o Spring reaproveita o contexto e o banco. O relógio é o real:
 * as datas são relativas a hoje, no fuso do {@link Calendario}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ContasELancamentosIntegracaoTest {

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
    ContasNoPassado contasNoPassado;
    UsuarioLogado usuario;
    LocalDate hoje;

    @BeforeEach
    void entrar() {
        SessoesDeTeste sessoes = new SessoesDeTeste(mvc, usuarioRepository, codificadorSenha, clock);
        api = new ApiFinanceira(mvc);
        contasNoPassado = new ContasNoPassado(jdbc);
        usuario = sessoes.usuarioAprovado();
        hoje = calendario.hoje();
    }

    /**
     * Exemplo do doc de domínio: a pessoa cria a conta com 4.100 hoje e depois lança o salário de 4.000 que
     * caiu dez dias antes (no doc, 05/12 com a conta criada em 15/12). O salário já estava no saldo informado,
     * então o saldo continua 4.100 e o saldo inicial vira 100.
     */
    @Test
    void fluxoDoDocSalarioAnteriorNaoMudaOSaldo() {
        MvcTestResult criada = api.criarConta(usuario, "Nubank", "4100.00");
        assertThat(criada).hasStatus(201);
        assertThat(criada).bodyJson().extractingPath("$.saldoAtual").isEqualTo("4100.00");
        assertThat(criada).bodyJson().extractingPath("$.saldoInformado").isEqualTo("4100.00");
        assertThat(criada).bodyJson().extractingPath("$.dataReferencia").isEqualTo(hoje.toString());
        UUID conta = UUID.fromString(ler(criada, "$.id"));

        LocalDate diaDoSalario = hoje.minusDays(10);
        MvcTestResult salario = api.criarLancamento(usuario, conta, "RECEITA", "4000.00", diaDoSalario, "Salário");
        assertThat(salario).hasStatus(201);
        assertThat(salario).bodyJson().extractingPath("$.valor").isEqualTo("4000.00");

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("4100.00");

        MvcTestResult extrato = api.listarLancamentos(usuario, conta, YearMonth.from(diaDoSalario));
        assertThat(extrato).hasStatusOk();
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'SALDO_INICIAL')].valor")
                .asArray()
                .containsExactly("100.00");
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'RECEITA')].descricao")
                .asArray()
                .containsExactly("Salário");
    }

    @Test
    void lancamentoDepoisDaDataDeReferenciaMudaOSaldo() {
        UUID conta = api.conta(usuario, "500.00");
        contasNoPassado.informadaEm(conta, hoje.minusDays(3));

        assertThat(api.criarLancamento(usuario, conta, "DESPESA", "-120.50", hoje, "Luz"))
                .hasStatus(201);

        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("379.50");
    }

    @Test
    void transferenciaMoveOValorEntreAsContasEExcluirDesfaz() {
        UUID corrente = api.conta(usuario, "1000.00");
        UUID reserva = api.conta(usuario, "0.00");
        contasNoPassado.informadaEm(corrente, hoje.minusDays(3));
        contasNoPassado.informadaEm(reserva, hoje.minusDays(3));

        MvcTestResult criada = api.criarTransferencia(usuario, corrente, reserva, "300.00", hoje);
        assertThat(criada).hasStatus(201);
        assertThat(criada).bodyJson().extractingPath("$.saida.valor").isEqualTo("-300.00");
        assertThat(criada).bodyJson().extractingPath("$.entrada.valor").isEqualTo("300.00");
        UUID transferencia = UUID.fromString(ler(criada, "$.transferenciaId"));
        assertThat(api.saldoAtual(usuario, corrente)).isEqualTo("700.00");
        assertThat(api.saldoAtual(usuario, reserva)).isEqualTo("300.00");

        assertThat(api.editarTransferencia(usuario, transferencia, "250.00", hoje.minusDays(1)))
                .hasStatusOk();
        assertThat(api.saldoAtual(usuario, corrente)).isEqualTo("750.00");
        assertThat(api.saldoAtual(usuario, reserva)).isEqualTo("250.00");

        assertThat(api.excluirTransferencia(usuario, transferencia)).hasStatus(204);
        assertThat(api.saldoAtual(usuario, corrente)).isEqualTo("1000.00");
        assertThat(api.saldoAtual(usuario, reserva)).isEqualTo("0.00");
    }

    /** Transferiu de manhã, cadastrou as contas à tarde com o saldo do banco e só depois lançou a transferência. */
    @Test
    void transferenciaQueJaEstavaNosSaldosNaoMudaNenhumDosDois() {
        UUID origem = api.conta(usuario, "800.00");
        UUID destino = api.conta(usuario, "200.00");

        MvcTestResult criada = api.criarTransferencia(usuario, origem, destino, "200.00", hoje, true, true);
        assertThat(criada).hasStatus(201);
        assertThat(criada)
                .bodyJson()
                .extractingPath("$.saida.incluidoNoSaldoInicial")
                .isEqualTo(true);
        assertThat(criada)
                .bodyJson()
                .extractingPath("$.entrada.incluidoNoSaldoInicial")
                .isEqualTo(true);
        UUID transferencia = UUID.fromString(ler(criada, "$.transferenciaId"));
        assertThat(api.saldoAtual(usuario, origem)).isEqualTo("800.00");
        assertThat(api.saldoAtual(usuario, destino)).isEqualTo("200.00");

        // Sem os campos, a edição mantém as respostas
        assertThat(api.editarTransferencia(usuario, transferencia, "150.00", hoje))
                .hasStatusOk();
        assertThat(api.saldoAtual(usuario, origem)).isEqualTo("800.00");
        assertThat(api.saldoAtual(usuario, destino)).isEqualTo("200.00");

        assertThat(api.editarTransferencia(usuario, transferencia, "150.00", hoje, true, false))
                .hasStatusOk();
        assertThat(api.saldoAtual(usuario, origem)).isEqualTo("800.00");
        assertThat(api.saldoAtual(usuario, destino)).isEqualTo("350.00");
    }

    @Test
    void transferenciaSemOsCamposDeInclusaoContaComoNaoIncluida() {
        UUID origem = api.conta(usuario, "800.00");
        UUID destino = api.conta(usuario, "200.00");

        api.transferencia(usuario, origem, destino, "200.00", hoje);

        assertThat(api.saldoAtual(usuario, origem)).isEqualTo("600.00");
        assertThat(api.saldoAtual(usuario, destino)).isEqualTo("400.00");
    }

    @Test
    void extratoMostraAOutraContaDaTransferenciaMesmoArquivada() {
        UUID corrente = UUID.fromString(ler(api.criarConta(usuario, "Corrente", "1000.00"), "$.id"));
        UUID reserva = UUID.fromString(ler(api.criarConta(usuario, "Reserva", "0.00"), "$.id"));
        api.transferencia(usuario, corrente, reserva, "300.00", hoje);
        api.despesa(usuario, corrente, hoje);
        assertThat(api.arquivarConta(usuario, reserva)).hasStatus(204);

        MvcTestResult extrato = api.listarLancamentos(usuario, corrente, YearMonth.from(hoje));

        assertThat(extrato).hasStatusOk();
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'TRANSFERENCIA')].outraConta.nome")
                .asArray()
                .containsExactly("Reserva");
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'TRANSFERENCIA')].outraConta.id")
                .asArray()
                .containsExactly(reserva.toString());
        assertThat(extrato)
                .bodyJson()
                .extractingPath("$[?(@.tipo == 'DESPESA')].outraConta")
                .asArray()
                .containsOnlyNulls();
    }

    @Test
    void corrigirSaldoDeHojeTrocaOSaldoInformado() {
        UUID conta = api.conta(usuario, "100.00");

        MvcTestResult corrigida = api.corrigirSaldo(usuario, conta, "250.75");

        assertThat(corrigida).hasStatusOk();
        assertThat(corrigida).bodyJson().extractingPath("$.saldoAtual").isEqualTo("250.75");
    }

    /** Roteiro do bug 1 da issue #110, pela API. */
    @Test
    void corrigirSaldoNaoDescontaDeNovoADespesaDeHoje() {
        UUID conta = api.conta(usuario, "1000.00");
        assertThat(api.criarLancamento(usuario, conta, "DESPESA", "-100.00", hoje, "Mercado"))
                .hasStatus(201);
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("900.00");

        MvcTestResult corrigida = api.corrigirSaldo(usuario, conta, "850.00");

        assertThat(corrigida).hasStatusOk();
        assertThat(corrigida).bodyJson().extractingPath("$.saldoAtual").isEqualTo("850.00");
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("850.00");
    }

    /** Roteiro do bug 1 da issue #218, pela API: o que uma correção já incluiu não conta de novo no aviso. */
    @Test
    void lancamentosDeHojeContaSoOQueAindaNaoFoiIncluido() {
        UUID conta = api.conta(usuario, "1000.00");
        assertThat(api.criarLancamento(usuario, conta, "RECEITA", "500.00", hoje, "Freela"))
                .hasStatus(201);
        assertThat(api.corrigirSaldo(usuario, conta, "1500.00")).hasStatusOk();
        assertThat(api.criarLancamento(usuario, conta, "DESPESA", "-1650.00", hoje, "Mercado"))
                .hasStatus(201);

        assertThat(api.lancamentosDeHoje(usuario, conta))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                {"quantidade":1,"total":"-1650.00"}""");
    }

    /** Roteiro do bug 2 da issue #110, pela API. */
    @Test
    void lancamentoComDataFuturaERecusado() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID reserva = api.conta(usuario, "0.00");

        MvcTestResult despesa =
                api.criarLancamento(usuario, conta, "DESPESA", "-300.00", hoje.plusMonths(1), "Aluguel");
        MvcTestResult transferencia = api.criarTransferencia(usuario, conta, reserva, "300.00", hoje.plusDays(1));

        for (MvcTestResult resultado : new MvcTestResult[] {despesa, transferencia}) {
            assertThat(resultado).hasStatus(422);
            assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
            assertThat(resultado)
                    .bodyJson()
                    .extractingPath("$.mensagem")
                    .isEqualTo("A data não pode ser depois de hoje.");
        }
        assertThat(api.saldoAtual(usuario, conta)).isEqualTo("1000.00");
        assertThat(api.saldoAtual(usuario, reserva)).isEqualTo("0.00");
    }

    @Test
    void editarParaDataFuturaERecusado() {
        UUID conta = api.conta(usuario, "1000.00");
        UUID despesa = api.despesa(usuario, conta, hoje);

        MvcTestResult resultado = api.editarLancamento(usuario, despesa, "-10.00", hoje.plusDays(1));

        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo("A data não pode ser depois de hoje.");
    }

    @Test
    void contaArquivadaSomeDaListaEContaComLancamentoNaoEExcluida() {
        UUID conta = api.conta(usuario, "100.00");
        api.despesa(usuario, conta, hoje);

        MvcTestResult exclusao = api.excluirConta(usuario, conta);
        assertThat(exclusao).hasStatus(422);
        assertThat(exclusao).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");

        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);
        assertThat(api.listarContas(usuario))
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(conta))
                .asArray()
                .isEmpty();
    }

    @Test
    void contaArquivadaApareceNasArquivadasComSaldoEDesarquivarTrazDeVolta() {
        UUID conta = api.conta(usuario, "100.00");
        api.despesa(usuario, conta, hoje);
        assertThat(api.arquivarConta(usuario, conta)).hasStatus(204);

        MvcTestResult arquivadas = api.listarContasArquivadas(usuario);
        assertThat(arquivadas).hasStatusOk();
        assertThat(arquivadas).bodyJson().extractingPath("$[0].id").isEqualTo(conta.toString());
        assertThat(arquivadas).bodyJson().extractingPath("$[0].arquivada").isEqualTo(true);
        assertThat(arquivadas).bodyJson().extractingPath("$.length()").isEqualTo(1);

        assertThat(api.desarquivarConta(usuario, conta)).hasStatus(204);
        assertThat(api.listarContasArquivadas(usuario))
                .bodyJson()
                .extractingPath("$.length()")
                .isEqualTo(0);
        assertThat(api.listarContas(usuario))
                .bodyJson()
                .extractingPath("$[?(@.id == '%s')]".formatted(conta))
                .asArray()
                .hasSize(1);
    }

    @Test
    void desarquivarContaAtivaE422() {
        UUID conta = api.conta(usuario, "100.00");

        MvcTestResult resultado = api.desarquivarConta(usuario, conta);

        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.mensagem").isEqualTo("A conta já está ativa.");
    }

    @Test
    void contaSemLancamentosEExcluida() {
        UUID conta = api.conta(usuario, "100.00");

        assertThat(api.excluirConta(usuario, conta)).hasStatus(204);
        assertThat(api.editarConta(usuario, conta, "Outra")).hasStatus(404);
    }

    @Test
    void valorQueNaoEStringDecimalComPontoEErroDeValidacao() {
        MvcTestResult resultado = api.criarConta(usuario, "Nubank", "4.100,00");

        assertThat(resultado).hasStatus(400);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("VALIDACAO");
        assertThat(resultado).bodyJson().extractingPath("$.campos[0].campo").isEqualTo("saldoDeHoje");
    }

    @Test
    void valorComMaisDeDuasCasasEErroDeValidacao() {
        UUID conta = api.conta(usuario, "100.00");

        MvcTestResult resultado = api.criarLancamento(usuario, conta, "DESPESA", "-10.001", hoje, "Mercado");

        assertThat(resultado).hasStatus(400);
        assertThat(resultado).bodyJson().extractingPath("$.campos[0].campo").isEqualTo("valor");
    }

    @Test
    void despesaComValorPositivoERegraDeNegocio() {
        UUID conta = api.conta(usuario, "100.00");

        MvcTestResult resultado = api.criarLancamento(usuario, conta, "DESPESA", "10.00", hoje, "Mercado");

        assertThat(resultado).hasStatus(422);
        assertThat(resultado).bodyJson().extractingPath("$.erro").isEqualTo("REGRA_DE_NEGOCIO");
    }

    @Test
    void extratoSemMesEMesInvalidoSaoRequisicaoInvalida() {
        UUID conta = api.conta(usuario, "100.00");

        assertThat(mvc.get()
                        .uri("/api/lancamentos?contaId={id}", conta)
                        .cookie(usuario.sessao().access()))
                .hasStatus(400);
        assertThat(mvc.get()
                        .uri("/api/lancamentos?contaId={id}&mes=dezembro", conta)
                        .cookie(usuario.sessao().access()))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.erro")
                .isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void semSessaoNaoAcessa() {
        assertThat(mvc.get().uri("/api/contas")).hasStatus(401);
    }
}
