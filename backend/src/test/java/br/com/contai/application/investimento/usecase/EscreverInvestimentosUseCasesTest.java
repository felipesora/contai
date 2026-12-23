package br.com.contai.application.investimento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.conta.usecase.DesarquivarContaUseCase;
import br.com.contai.application.conta.usecase.ExcluirContaUseCase;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Item;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Tipo;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.EditarTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.ExcluirTransferenciaUseCase;
import br.com.contai.application.lancamento.usecase.TransferenciasDeTeste;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** As escritas de investimento. Sem banco, a recusa não desfaz nada: isso fica nos testes de integração. */
class EscreverInvestimentosUseCasesTest {

    private static final LocalDate DIA_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DIA_12 = LocalDate.of(2026, 12, 12);
    private static final String FICARIA_NEGATIVO = "Com essa mudança o produto ficaria com valor negativo.";

    private final CenarioContas cenario = new CenarioContas();
    private final Clock relogio = new RelogioQueAnda();

    private final CriarTransferenciaUseCase criarTransferencia = new CriarTransferenciaUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, relogio);
    private final EditarTransferenciaUseCase editarTransferencia = TransferenciasDeTeste.editar(cenario);
    private final ExcluirTransferenciaUseCase excluirTransferencia = TransferenciasDeTeste.excluir(cenario);

    private final CalculadoraDeInvestimentos calculadora =
            new CalculadoraDeInvestimentos(cenario.lancamentos, cenario.valoresInformados);
    private final DetalharInvestimentoUseCase detalhar =
            new DetalharInvestimentoUseCase(cenario.contas, cenario.lancamentos, calculadora, cenario.usuarioLogado);
    private final ProdutosDoUsuario produtos =
            new ProdutosDoUsuario(cenario.contas, cenario.contasDoUsuario, cenario.usuarioLogado);
    private final ConferenciaDoValor conferencia = new ConferenciaDoValor(calculadora);
    private final ValoresDoProduto valores = new ValoresDoProduto(cenario.valoresInformados, relogio);
    private final MovimentacoesDoProduto movimentacoes =
            new MovimentacoesDoProduto(produtos, cenario.lancamentos, conferencia, cenario.usuarioLogado);

    private final CriarInvestimentoUseCase criar = new CriarInvestimentoUseCase(
            cenario.contas,
            cenario.lancamentos,
            produtos,
            criarTransferencia,
            conferencia,
            valores,
            detalhar,
            cenario.usuarioLogado,
            cenario.calendario,
            relogio);
    private final EditarInvestimentoUseCase editar =
            new EditarInvestimentoUseCase(produtos, cenario.contas, cenario.recalculador, conferencia, detalhar);
    private final AplicarUseCase aplicar =
            new AplicarUseCase(produtos, criarTransferencia, conferencia, detalhar, cenario.calendario);
    private final ResgatarUseCase resgatar =
            new ResgatarUseCase(produtos, criarTransferencia, conferencia, valores, detalhar, cenario.calendario);
    private final EditarMovimentacaoUseCase editarMovimentacao = new EditarMovimentacaoUseCase(
            movimentacoes, editarTransferencia, conferencia, detalhar, cenario.calendario);
    private final ExcluirMovimentacaoUseCase excluirMovimentacao =
            new ExcluirMovimentacaoUseCase(movimentacoes, excluirTransferencia, conferencia);
    private final InformarValorUseCase informar =
            new InformarValorUseCase(produtos, conferencia, valores, detalhar, cenario.calendario);
    private final EditarValorUseCase editarValor =
            new EditarValorUseCase(produtos, conferencia, cenario.valoresInformados, detalhar, cenario.calendario);
    private final ExcluirValorUseCase excluirValor =
            new ExcluirValorUseCase(produtos, conferencia, cenario.valoresInformados);
    private final ArquivarInvestimentoUseCase arquivar = new ArquivarInvestimentoUseCase(
            produtos, new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas));
    private final DesarquivarInvestimentoUseCase desarquivar = new DesarquivarInvestimentoUseCase(
            produtos, new DesarquivarContaUseCase(cenario.contasDoUsuario, cenario.contas));
    private final ExcluirInvestimentoUseCase excluir = new ExcluirInvestimentoUseCase(
            produtos,
            cenario.lancamentos,
            new ExcluirContaUseCase(
                    cenario.contasDoUsuario,
                    cenario.contas,
                    cenario.lancamentos,
                    cenario.recorrencias,
                    cenario.cartoes));

    private UUID nubank;

    /** Um segundo a cada leitura: no mesmo dia, a ordem dos registros importa. */
    private static class RelogioQueAnda extends Clock {

        private Instant agora = CenarioContas.AGORA;

        @Override
        public Instant instant() {
            agora = agora.plusSeconds(1);
            return agora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @BeforeEach
    void contaComum() {
        nubank = cenario.conta("Nubank", "10000.00", DIA_1);
    }

    // ---------- atalhos ----------

    private static BigDecimal reais(String valor) {
        return new BigDecimal(valor);
    }

    /** Produto criado com uma aplicação do Nubank na data. */
    private UUID produto(String valor, LocalDate data) {
        return criar.comAplicacao("CDB", "CDB", null, nubank, reais(valor), data, false)
                .produto()
                .id();
    }

    private DetalheDoInvestimentoDto aplicar(UUID produto, String valor, LocalDate data) {
        return aplicar.executar(produto, nubank, reais(valor), data, null, false);
    }

    private DetalheDoInvestimentoDto resgatar(UUID produto, String valor, LocalDate data) {
        return resgatar.executar(produto, nubank, reais(valor), data, null, false, false);
    }

    private DetalheDoInvestimentoDto resgatarTudo(UUID produto, String valor, LocalDate data) {
        return resgatar.executar(produto, nubank, reais(valor), data, null, false, true);
    }

    private DetalheDoInvestimentoDto informar(UUID produto, String valor, LocalDate data) {
        return informar.executar(produto, reais(valor), data);
    }

    private DetalheDoInvestimentoDto editarMovimentacao(UUID produto, UUID id, String valor, LocalDate data) {
        return editarMovimentacao.executar(produto, id, reais(valor), data, null, null);
    }

    private Item doTipo(UUID produto, Tipo tipo) {
        return detalhar.executar(produto).historico().stream()
                .filter(i -> i.tipo() == tipo)
                .findFirst()
                .orElseThrow();
    }

    private void confere(UUID produto, String aplicado, String resgatado, String valorAtual, String rendimento) {
        var n = detalhar.executar(produto).produto().numeros();
        assertThat(n.aplicado()).as("aplicado").isEqualByComparingTo(aplicado);
        assertThat(n.resgatado()).as("resgatado").isEqualByComparingTo(resgatado);
        assertThat(n.valorAtual()).as("valor atual").isEqualByComparingTo(valorAtual);
        if (rendimento == null) {
            assertThat(n.rendimento()).as("rendimento").isNull();
        } else {
            assertThat(n.rendimento()).as("rendimento").isEqualByComparingTo(rendimento);
        }
    }

    private static void recusado(ThrowingCallable escrita, String mensagem) {
        assertThatThrownBy(escrita).isInstanceOf(RegraDeNegocioException.class).hasMessage(mensagem);
    }

    private static void naoEncontrado(ThrowingCallable escrita) {
        assertThatThrownBy(escrita).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- criar ----------

    @Test
    void criaComOQueJaEstavaAplicadoSemMexerNasOutrasContas() {
        UUID id = criar.comJaAplicado("CDB 2028", "CDB", "Nubank", reais("2000.00"), reais("2096.10"))
                .produto()
                .id();

        confere(id, "2000", "0", "2096.10", "96.10");
        assertThat(detalhar.executar(id).produto().dataReferencia()).isEqualTo(HOJE);
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("10000.00");
    }

    @Test
    void valorDeHojeEOpcionalEAplicadoPrecisaSerMaiorQueZero() {
        UUID id = criar.comJaAplicado("CDB", "CDB", null, reais("2000.00"), null)
                .produto()
                .id();
        confere(id, "2000", "0", "2000", null);

        recusado(
                () -> criar.comJaAplicado("CDB", "CDB", null, reais("0.00"), null),
                "O valor já aplicado precisa ser maior que zero.");
    }

    @Test
    void criaComAplicacaoNoPassadoEComecaNaDataDela() {
        UUID id = produto("500.00", DIA_10);

        confere(id, "500", "0", "500", null);
        assertThat(detalhar.executar(id).produto().dataReferencia()).isEqualTo(DIA_10);
        assertThat(detalhar.executar(id).produto().aplicadoInicial()).isZero();
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("9500.00");
    }

    /** O saldo informado do Nubank, no dia 1, já não tinha esse dinheiro. */
    @Test
    void aplicacaoIncluidaNoSaldoDaContaNaoMudaOSaldoDelaEMudaOProduto() {
        UUID id = criar.comAplicacao("CDB", "CDB", null, nubank, reais("500.00"), DIA_1, true)
                .produto()
                .id();

        confere(id, "500", "0", "500", null);
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("10000.00");
    }

    // ---------- editar o produto ----------

    @Test
    void mudarOAplicadoInicialNaoMoveADataDeReferenciaNemAsTransferencias() {
        UUID conta = cenario.conta("CDB antigo", "1000.00", DIA_10);
        criarTransferencia.executar(nubank, conta, reais("300.00"), DIA_1, null, false, false); // já nos 1.000
        criarTransferencia.executar(nubank, conta, reais("200.00"), DIA_12, null, false, false);
        cenario.virarInvestimento(conta);
        confere(conta, "1200", "0", "1200", null);

        var produto = editar.executar(conta, "CDB novo", "LCI", "Inter", reais("900.00"))
                .produto();

        assertThat(produto.nome()).isEqualTo("CDB novo");
        assertThat(produto.tipo()).isEqualTo("LCI");
        assertThat(produto.instituicao()).isEqualTo("Inter");
        assertThat(produto.aplicadoInicial()).isEqualByComparingTo("900.00"); // era 700
        assertThat(produto.dataReferencia()).isEqualTo(DIA_10);
        confere(conta, "1400", "0", "1400", null);
    }

    @Test
    void aplicadoInicialNaoPodeSerNegativoNemDeixarOProdutoNegativo() {
        UUID id = criar.comJaAplicado("CDB", "CDB", null, reais("1000.00"), null)
                .produto()
                .id();
        resgatar(id, "600.00", HOJE);

        recusado(
                () -> editar.executar(id, "CDB", "CDB", null, reais("-1.00")),
                "O valor já aplicado não pode ser negativo.");
        recusado(() -> editar.executar(id, "CDB", "CDB", null, reais("599.99")), FICARIA_NEGATIVO);
    }

    // ---------- aplicar e resgatar ----------

    @Test
    void aplicaEResgataParteSemMudarORendimento() {
        UUID id = produto("6000.00", DIA_10);
        informar(id, "6300.00", DIA_10);
        aplicar(id, "500.00", DIA_12);
        resgatar(id, "800.00", HOJE);

        confere(id, "6500", "800", "6000", "300");
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("4300.00");
    }

    @Test
    void resgateMaiorQueOValorERecusadoComOValorNaMensagem() {
        UUID id = produto("1000.00", DIA_10);

        recusado(
                () -> resgatar(id, "1000.01", HOJE),
                "Este produto vale R$ 1.000,00 no ContAI. Atualize o valor antes ou marque que resgatou tudo.");
    }

    /** O valor atual não muda com um resgate anterior ao último valor informado: a conferência é no dia dele. */
    @Test
    void resgateAtrasadoNaoPassaDoQueOProdutoValiaNoDia() {
        UUID id = produto("1000.00", DIA_1);
        informar(id, "1000.00", HOJE);

        recusado(
                () -> resgatar(id, "5000.00", DIA_12),
                "Em 12/12/2026 este produto valia R$ 1.000,00 no ContAI. Informe antes quanto ele valia nesse dia.");
    }

    @Test
    void resgateAtrasadoMaiorQueOValorDeHojePassaSeCabiaNoDia() {
        UUID id = produto("10000.00", DIA_1);
        informar(id, "2000.00", HOJE);

        resgatar(id, "8000.00", DIA_12);

        confere(id, "10000", "8000", "2000", "0");
    }

    @Test
    void editarUmResgateAtrasadoTambemConfereODia() {
        UUID id = produto("1000.00", DIA_1);
        informar(id, "700.00", HOJE);
        resgatar(id, "300.00", DIA_12);
        UUID resgate = doTipo(id, Tipo.RESGATE).transferenciaId();

        editarMovimentacao(id, resgate, "1000.00", DIA_12);
        assertThatThrownBy(() -> editarMovimentacao(id, resgate, "1000.01", DIA_12))
                .hasMessageStartingWith("Em 12/12/2026 este produto valia R$ 1.000,00");
    }

    @Test
    void contaPrecisaSerComumAtivaEDoUsuario() {
        UUID id = produto("1000.00", DIA_10);
        UUID outro = produto("1000.00", DIA_10);
        UUID arquivada = cenario.conta("Velha", "10.00");
        Conta velha = cenario.contas.guardada(arquivada).orElseThrow();
        velha.arquivar();
        cenario.contas.salvar(velha);

        recusado(
                () -> aplicar.executar(id, outro, reais("1.00"), HOJE, null, false),
                "Escolha uma conta comum: não dá para transferir entre dois produtos.");
        recusado(
                () -> resgatar.executar(id, arquivada, reais("1.00"), HOJE, null, false, false),
                "A conta está arquivada.");
        recusado(() -> aplicar(id, "0.00", HOJE), "O valor da transferência precisa ser maior que zero.");
    }

    @Test
    void dataNaoPodeSerFuturaNemAnteriorAoCadastro() {
        UUID id = produto("1000.00", DIA_10);
        String cadastro = "Este produto foi cadastrado com a data de 10/12/2026. Use essa data ou uma depois dela: "
                + "o que veio antes já está no valor aplicado.";

        recusado(() -> aplicar(id, "1.00", DIA_10.minusDays(1)), cadastro);
        recusado(() -> resgatar(id, "1.00", DIA_10.minusDays(1)), cadastro);
        recusado(() -> informar(id, "1.00", DIA_10.minusDays(1)), cadastro);
        recusado(() -> aplicar(id, "1.00", AMANHA), "A data não pode ser depois de hoje.");
        recusado(() -> informar(id, "1.00", AMANHA), "A data não pode ser depois de hoje.");
    }

    // ---------- resgate total ----------

    @Test
    void resgateTotalComRendimentoZeraOProduto() {
        UUID id = produto("1000.00", DIA_10);

        resgatarTudo(id, "1050.00", HOJE);

        confere(id, "1000", "1050", "0", "50");
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("10050.00");
    }

    @Test
    void resgateTotalComPerda() {
        UUID id = produto("1000.00", DIA_10);

        resgatarTudo(id, "946.50", HOJE);

        confere(id, "1000", "946.50", "0", "-53.50");
    }

    @Test
    void resgateTotalFicaNoLugarDoValorInformadoNoMesmoDia() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1030.00", HOJE);

        resgatarTudo(id, "1050.00", HOJE);

        confere(id, "1000", "1050", "0", "50");
        assertThat(detalhar.executar(id).historico())
                .extracting(Item::tipo)
                .containsExactly(Tipo.RESGATE, Tipo.VALOR, Tipo.APLICACAO);
    }

    @Test
    void resgateTotalComRegistroPosteriorERecusado() {
        String mensagem = "Há movimentações depois desta data. Para resgatar tudo, use uma data mais recente.";
        UUID comAplicacao = produto("1000.00", DIA_10);
        aplicar(comAplicacao, "10.00", HOJE);
        recusado(() -> resgatarTudo(comAplicacao, "1000.00", DIA_12), mensagem);

        UUID comValor = produto("1000.00", DIA_10);
        informar(comValor, "1000.00", HOJE);
        recusado(() -> resgatarTudo(comValor, "1000.00", DIA_12), mensagem);
    }

    @Test
    void excluirOuDiminuirUmResgateTotalMantemOValorQueEleGravou() {
        UUID id = produto("1000.00", DIA_10);
        resgatarTudo(id, "1050.00", HOJE);
        UUID resgate = doTipo(id, Tipo.RESGATE).transferenciaId();

        editarMovimentacao(id, resgate, "1040.00", HOJE);
        confere(id, "1000", "1040", "10", "50");
        excluirMovimentacao.executar(id, resgate);
        confere(id, "1000", "0", "1050", "50");
    }

    @Test
    void aumentarUmResgateTotalERecusado() {
        UUID id = produto("1000.00", DIA_10);
        resgatarTudo(id, "1050.00", HOJE);
        UUID resgate = doTipo(id, Tipo.RESGATE).transferenciaId();

        recusado(() -> editarMovimentacao(id, resgate, "1060.00", HOJE), FICARIA_NEGATIVO);
    }

    // ---------- editar e excluir movimentações ----------

    @Test
    void editarMovimentacaoAcertaAContaEOProduto() {
        UUID id = produto("1000.00", DIA_10);
        UUID aplicacao = doTipo(id, Tipo.APLICACAO).transferenciaId();

        editarMovimentacao(id, aplicacao, "700.00", DIA_12);

        confere(id, "700", "0", "700", null);
        assertThat(cenario.saldo(nubank)).isEqualByComparingTo("9300.00");
    }

    @Test
    void aplicacaoDeQueUmResgateDependeNaoDiminui() {
        UUID id = produto("1000.00", DIA_10);
        resgatar(id, "600.00", HOJE);
        UUID aplicacao = doTipo(id, Tipo.APLICACAO).transferenciaId();

        recusado(() -> editarMovimentacao(id, aplicacao, "599.99", DIA_10), FICARIA_NEGATIVO);
    }

    @Test
    void aplicacaoDeQueUmResgateDependeNaoSeExclui() {
        UUID id = produto("1000.00", DIA_10);
        resgatar(id, "600.00", HOJE);
        UUID aplicacao = doTipo(id, Tipo.APLICACAO).transferenciaId();

        recusado(() -> excluirMovimentacao.executar(id, aplicacao), FICARIA_NEGATIVO);
    }

    @Test
    void movimentacaoAnteriorAoCadastroSeEditaSemMudarADataESeExclui() {
        UUID conta = cenario.conta("CDB antigo", "1000.00", DIA_10);
        UUID antiga = criarTransferencia
                .executar(nubank, conta, reais("300.00"), DIA_1, null, false, false)
                .transferenciaId();
        cenario.virarInvestimento(conta);

        editarMovimentacao(conta, antiga, "400.00", DIA_1);
        confere(conta, "1000", "0", "1000", null);
        assertThatThrownBy(() -> editarMovimentacao(conta, antiga, "400.00", DIA_1.plusDays(1)))
                .hasMessageContaining("10/12/2026");

        excluirMovimentacao.executar(conta, antiga);
        confere(conta, "1000", "0", "1000", null);
    }

    /** "Já estava no saldo" do lado do produto: gravar false aqui somaria os 300 de novo. */
    @Test
    void editarMovimentacaoAntigaMantemAInclusaoDoLadoDoProduto() {
        UUID conta = cenario.conta("CDB antigo", "1000.00", DIA_10);
        UUID antiga = criarTransferencia
                .executar(nubank, conta, reais("300.00"), DIA_10, null, false, true)
                .transferenciaId();
        cenario.virarInvestimento(conta);

        editarMovimentacao.executar(conta, antiga, reais("300.00"), DIA_10, "Só a descrição", false);

        confere(conta, "1000", "0", "1000", null);
    }

    @Test
    void transferenciaAntigaEntreProdutosConfereOsDois() {
        UUID origem = cenario.conta("A", "1000.00", DIA_1);
        UUID destino = cenario.conta("B", "0.00", DIA_1);
        UUID antiga = criarTransferencia
                .executar(origem, destino, reais("400.00"), DIA_10, null, false, false)
                .transferenciaId();
        cenario.virarInvestimento(origem);
        cenario.virarInvestimento(destino);
        resgatar(destino, "300.00", HOJE);

        // Pedido pela origem, que só ganharia; quem ficaria negativo é o destino
        recusado(() -> editarMovimentacao(origem, antiga, "299.00", DIA_10), FICARIA_NEGATIVO);
    }

    @Test
    void transferenciaQueNaoEDoProdutoE404() {
        UUID id = produto("1000.00", DIA_10);
        UUID outro = produto("1000.00", DIA_10);
        UUID doOutro = doTipo(outro, Tipo.APLICACAO).transferenciaId();

        naoEncontrado(() -> editarMovimentacao(id, doOutro, "1.00", HOJE));
        naoEncontrado(() -> excluirMovimentacao.executar(id, doOutro));
        naoEncontrado(() -> excluirMovimentacao.executar(id, UUID.randomUUID()));
        // A transferência é do Nubank, mas ele não é um produto
        naoEncontrado(() -> excluirMovimentacao.executar(nubank, doOutro));
    }

    // ---------- valor informado ----------

    @Test
    void informarDeNovoNoMesmoDiaSubstituiEContaOQueJaFoiRegistrado() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1010.00", HOJE);
        UUID primeiro = doTipo(id, Tipo.VALOR).id();
        aplicar(id, "100.00", HOJE);
        confere(id, "1100", "0", "1110", "10");

        informar(id, "1120.00", HOJE);

        confere(id, "1100", "0", "1120", "20");
        assertThat(doTipo(id, Tipo.VALOR).id()).isEqualTo(primeiro);
    }

    @Test
    void editarOValorNaoMudaAOrdemNoDia() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1010.00", HOJE);
        aplicar(id, "100.00", HOJE);

        editarValor.executar(id, doTipo(id, Tipo.VALOR).id(), reais("1015.00"), HOJE);

        confere(id, "1100", "0", "1115", "15");
    }

    @Test
    void editarParaUmDiaQueJaTemValorERecusado() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1010.00", DIA_12);
        informar(id, "1020.00", HOJE);
        UUID maisNovo = doTipo(id, Tipo.VALOR).id();

        recusado(
                () -> editarValor.executar(id, maisNovo, reais("1.00"), DIA_12),
                "Já existe um valor informado nesse dia.");
    }

    @Test
    void excluirOValorVoltaAoAnterior() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1010.00", DIA_12);
        informar(id, "1020.00", HOJE);

        excluirValor.executar(id, doTipo(id, Tipo.VALOR).id());
        confere(id, "1000", "0", "1010", "10");
        excluirValor.executar(id, doTipo(id, Tipo.VALOR).id());
        confere(id, "1000", "0", "1000", null);
    }

    @Test
    void valorAceitaZeroENaoNegativoNemDeixaOProdutoNegativo() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "0.00", HOJE);
        confere(id, "1000", "0", "0", "-1000");
        recusado(() -> informar(id, "-0.01", HOJE), "O valor do produto não pode ser negativo.");

        UUID resgatado = produto("1000.00", DIA_10);
        resgatar(resgatado, "600.00", HOJE);
        recusado(() -> informar(resgatado, "599.99", DIA_12), FICARIA_NEGATIVO);
    }

    @Test
    void excluirUmValorDeQueUmResgateDependeERecusado() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1500.00", DIA_12);
        resgatar(id, "1400.00", HOJE);
        UUID valor = doTipo(id, Tipo.VALOR).id();

        recusado(() -> excluirValor.executar(id, valor), FICARIA_NEGATIVO);
    }

    @Test
    void valorDeOutroProdutoE404() {
        UUID id = produto("1000.00", DIA_10);
        UUID outro = produto("1000.00", DIA_10);
        informar(outro, "1.00", HOJE);
        UUID doOutro = doTipo(outro, Tipo.VALOR).id();

        naoEncontrado(() -> editarValor.executar(id, doOutro, reais("1.00"), HOJE));
        naoEncontrado(() -> excluirValor.executar(id, doOutro));
    }

    // ---------- produto que já era negativo ----------

    @Test
    void produtoQueJaEraNegativoAceitaSoOQueNaoPiora() {
        UUID conta = cenario.conta("CDB antigo", "100.00", DIA_1);
        criarTransferencia.executar(conta, nubank, reais("300.00"), DIA_10, null, false, false);
        cenario.virarInvestimento(conta);
        confere(conta, "100", "300", "-200", null);

        aplicar(conta, "50.00", HOJE);
        confere(conta, "150", "300", "-150", null);

        recusado(
                () -> resgatar(conta, "1.00", HOJE),
                "Este produto vale -R$ 150,00 no ContAI. Atualize o valor antes ou marque que resgatou tudo.");
    }

    // ---------- arquivar e excluir ----------

    @Test
    void produtoArquivadoSoAceitaDesarquivar() {
        UUID id = produto("1000.00", DIA_10);
        informar(id, "1000.00", HOJE);
        UUID aplicacao = doTipo(id, Tipo.APLICACAO).transferenciaId();
        UUID valor = doTipo(id, Tipo.VALOR).id();
        recusado(() -> desarquivar.executar(id), "Este produto já está ativo.");
        arquivar.executar(id);

        String arquivado = "Este produto está arquivado. Desarquive-o para mudar algo.";
        recusado(() -> editar.executar(id, "X", "CDB", null, reais("0.00")), arquivado);
        recusado(() -> aplicar(id, "1.00", HOJE), arquivado);
        recusado(() -> resgatar(id, "1.00", HOJE), arquivado);
        recusado(() -> editarMovimentacao(id, aplicacao, "1.00", DIA_10), arquivado);
        recusado(() -> excluirMovimentacao.executar(id, aplicacao), arquivado);
        recusado(() -> informar(id, "1.00", HOJE), arquivado);
        recusado(() -> editarValor.executar(id, valor, reais("1.00"), HOJE), arquivado);
        recusado(() -> excluirValor.executar(id, valor), arquivado);
        recusado(() -> arquivar.executar(id), arquivado);
        recusado(() -> excluir.executar(id), arquivado);

        desarquivar.executar(id);
        aplicar(id, "1.00", HOJE);
    }

    @Test
    void soExcluiProdutoSemMovimentacao() {
        UUID vazio = criar.comJaAplicado("CDB", "CDB", null, reais("10.00"), reais("11.00"))
                .produto()
                .id();
        excluir.executar(vazio);
        assertThat(cenario.contas.guardada(vazio)).isEmpty();

        UUID id = produto("1000.00", DIA_10);
        recusado(
                () -> excluir.executar(id),
                "Este produto tem movimentações e não pode ser excluído. Arquive: o histórico continua.");
    }

    @Test
    void contaComumNaoEProduto() {
        assertThat(cenario.contas.guardada(nubank).orElseThrow().getTipo()).isEqualTo(TipoConta.CORRENTE);

        naoEncontrado(() -> editar.executar(nubank, "X", "CDB", null, reais("0.00")));
        naoEncontrado(() -> informar(nubank, "1.00", HOJE));
        naoEncontrado(() -> arquivar.executar(nubank));
        naoEncontrado(() -> excluir.executar(nubank));
    }
}
