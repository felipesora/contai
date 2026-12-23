package br.com.contai.application.painel.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.fatura.usecase.PagarFaturaUseCase;
import br.com.contai.application.investimento.usecase.CalculadoraDeInvestimentos;
import br.com.contai.application.painel.dto.SaldosDto;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoNoCartaoUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.PularPrevistoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.painel.model.SaldoPrevisto;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Hoje é 14/12/2026. A conta Nubank foi informada em 01/12, com 3.000. O cartão fecha 10 e vence 17: a fatura de
 * 12/2026 fechou em 10/12 e vence em 17/12; a aberta é a de 01/2027, que fecha em 11/01 e vence em janeiro; a de
 * 02/2027 vence em fevereiro.
 */
class SaldosDoPainelUseCaseTest {

    private static final YearMonth OUTUBRO = YearMonth.of(2026, 10);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = MES_ATUAL;
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID nubank = cenario.conta("Nubank", "3000.00", LocalDate.of(2026, 12, 1));
    private final UUID cartao = guardarCartao();

    private final SaldosDoPainelUseCase saldos = new SaldosDoPainelUseCase(
            cenario.contas,
            cenario.lancamentos,
            new CalculadoraDeInvestimentos(cenario.lancamentos, cenario.valoresInformados),
            new CompromissosPendentes(
                    cenario.recorrencias,
                    cenario.ocorrencias,
                    cenario.cartoes,
                    cenario.compras,
                    cenario.faturas,
                    cenario.usuarioLogado),
            cenario.usuarioLogado,
            cenario.calendario);
    private final ConfirmarPrevistoUseCase confirmar = new ConfirmarPrevistoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.ocorrencias,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final ConfirmarPrevistoNoCartaoUseCase confirmarNoCartao = new ConfirmarPrevistoNoCartaoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.ocorrencias,
            cenario.calendario,
            cenario.clock);
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);
    private final PagarFaturaUseCase pagar = new PagarFaturaUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.contasDoUsuario,
            cenario.compras,
            cenario.faturas,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    // ---------- a conta da issue ----------

    @Test
    void exemploDaIssue() {
        naConta("Freela", "500.00", 20, DEZEMBRO);
        naConta("Aluguel", "-800.00", 20, DEZEMBRO);
        compra("-1200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO);

        SaldosDto dezembro = saldos.executar(DEZEMBRO);

        assertThat(dezembro.mes()).isEqualTo(DEZEMBRO);
        assertThat(dezembro.saldoAtual()).isEqualByComparingTo("3000.00");
        assertThat(dezembro.totalInvestido()).isEqualByComparingTo("0.00");
        previsto(dezembro, "1500.00", "500.00", "-800.00", "-1200.00");
    }

    @Test
    void mesAtualSeguinteEPassado() {
        naConta("Freela", "500.00", 20, DEZEMBRO);
        naConta("Aluguel", "-800.00", 20, DEZEMBRO);
        compra("-1200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO);

        previsto(saldos.executar(DEZEMBRO), "1500.00", "500.00", "-800.00", "-1200.00");
        previsto(saldos.executar(JANEIRO), "1200.00", "1000.00", "-1600.00", "-1200.00");
        SaldosDto novembro = saldos.executar(NOVEMBRO);
        assertThat(novembro.previsto()).isNull();
        assertThat(novembro.saldoAtual()).isEqualByComparingTo("3000.00");
    }

    @Test
    void ateVinteEQuatroMesesAFrente() {
        assertThat(saldos.executar(DEZEMBRO.plusMonths(24)).previsto()).isNotNull();

        assertThatThrownBy(() -> saldos.executar(DEZEMBRO.plusMonths(25)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Escolha um mês até 24 meses à frente.");
    }

    // ---------- recorrências ----------

    @Test
    void atrasadoDeDoisMesesAtrasContaUmaVezEmQualquerMes() {
        naConta("Aluguel", "-100.00", 20, OUTUBRO);

        // Outubro e novembro atrasados, mais um por mês até o escolhido
        assertThat(saldos.executar(DEZEMBRO).previsto().despesas()).isEqualByComparingTo("-300.00");
        assertThat(saldos.executar(JANEIRO).previsto().despesas()).isEqualByComparingTo("-400.00");
        assertThat(saldos.executar(FEVEREIRO).previsto().despesas()).isEqualByComparingTo("-500.00");
    }

    @Test
    void puladoEEncerradoNaoEntram() {
        UUID academia = naConta("Academia", "-100.00", 20, DEZEMBRO);
        pular.executar(academia, DEZEMBRO);
        Recorrencia curso = recorrencia("Curso", "-50.00", nubank, null, 20, NOVEMBRO);
        curso.encerrar(NOVEMBRO, null, NOVEMBRO);
        cenario.recorrencias.salvar(curso);

        // Só a academia de janeiro e o curso de novembro, atrasado
        assertThat(saldos.executar(JANEIRO).previsto().despesas()).isEqualByComparingTo("-150.00");
    }

    @Test
    void confirmarPeloValorPrevistoMudaOSaldoAtualENaoOPrevisto() {
        UUID freela = naConta("Freela", "500.00", 20, DEZEMBRO);
        UUID aluguel = naConta("Aluguel", "-800.00", 20, DEZEMBRO);
        SaldoPrevisto antes = saldos.executar(JANEIRO).previsto();

        confirmar.executar(freela, DEZEMBRO, new BigDecimal("500.00"), HOJE, nubank, false);
        confirmar.executar(aluguel, DEZEMBRO, new BigDecimal("-800.00"), HOJE, nubank, false);

        SaldosDto depois = saldos.executar(JANEIRO);
        assertThat(depois.saldoAtual()).isEqualByComparingTo("2700.00");
        assertThat(depois.previsto().saldo()).isEqualByComparingTo(antes.saldo());
        assertThat(depois.previsto().receitas()).isEqualByComparingTo("500.00");
        assertThat(depois.previsto().despesas()).isEqualByComparingTo("-800.00");
    }

    @Test
    void oQueJaEstavaNoSaldoInformadoNaoMudaOSaldoAtualEMudaOPrevisto() {
        UUID aluguel = naConta("Aluguel", "-800.00", 1, DEZEMBRO);

        confirmar.executar(aluguel, DEZEMBRO, new BigDecimal("-800.00"), LocalDate.of(2026, 12, 1), nubank, true);

        SaldosDto depois = saldos.executar(DEZEMBRO);
        assertThat(depois.saldoAtual()).isEqualByComparingTo("3000.00");
        previsto(depois, "3000.00", "0.00", "0.00", "0.00");
    }

    // ---------- cartão ----------

    @Test
    void netflixNoCartaoContaNaFaturaAntesEDepoisDeConfirmada() {
        UUID netflix = noCartao("Netflix", "-40.00", 15, DEZEMBRO);

        // 15/12 é da fatura de janeiro, e não conta em dezembro, que é o mês da data
        previsto(saldos.executar(DEZEMBRO), "3000.00", "0.00", "0.00", "0.00");
        SaldoPrevisto antes = saldos.executar(JANEIRO).previsto();
        assertThat(antes.faturas()).isEqualByComparingTo("-40.00");
        assertThat(antes.despesas()).isEqualByComparingTo("0.00");

        confirmarNoCartao.executar(netflix, DEZEMBRO, new BigDecimal("-40.00"), HOJE, cartao);

        SaldosDto depois = saldos.executar(JANEIRO);
        assertThat(depois.saldoAtual()).isEqualByComparingTo("3000.00");
        assertThat(depois.previsto()).isEqualTo(antes);
    }

    @Test
    void pagarAFaturaBaixaOSaldoAtualENaoMudaOPrevisto() {
        compra("-1200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO);
        SaldoPrevisto antes = saldos.executar(DEZEMBRO).previsto();

        pagar.executar(cartao, DEZEMBRO, HOJE, nubank, new BigDecimal("-1200.00"), false);

        SaldosDto depois = saldos.executar(DEZEMBRO);
        assertThat(depois.saldoAtual()).isEqualByComparingTo("1800.00");
        assertThat(depois.previsto().saldo()).isEqualByComparingTo(antes.saldo());
        assertThat(depois.previsto().faturas()).isEqualByComparingTo("0.00");
    }

    @Test
    void recorrenciaQueCairiaNumaFaturaPagaContaNaAberta() {
        noCartao("Spotify", "-30.00", 5, DEZEMBRO);
        compra("-100.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO);
        assertThat(saldos.executar(DEZEMBRO).previsto().faturas()).isEqualByComparingTo("-130.00");

        pagar.executar(cartao, DEZEMBRO, HOJE, nubank, new BigDecimal("-100.00"), false);

        assertThat(saldos.executar(DEZEMBRO).previsto().faturas()).isEqualByComparingTo("0.00");
        // O de dezembro, que caiu na fatura paga, e o de janeiro, que é da aberta
        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("-60.00");
    }

    @Test
    void compraEmTresVezesVistaDeUmDoisETresMeses() {
        compra("-300.00", 3, HOJE, JANEIRO);

        assertThat(saldos.executar(DEZEMBRO).previsto().faturas()).isEqualByComparingTo("0.00");
        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("-100.00");
        assertThat(saldos.executar(FEVEREIRO).previsto().faturas()).isEqualByComparingTo("-200.00");
        assertThat(saldos.executar(MARCO).previsto().faturas()).isEqualByComparingTo("-300.00");
    }

    @Test
    void faturaComCreditoContaZeroEASeguinteContaAbatida() {
        compra("-100.00", 1, HOJE, JANEIRO);
        compra("150.00", 1, HOJE, JANEIRO);
        compra("-70.00", 1, HOJE, FEVEREIRO);

        assertThat(saldos.executar(JANEIRO).previsto().faturas()).isEqualByComparingTo("0.00");
        assertThat(saldos.executar(FEVEREIRO).previsto().faturas()).isEqualByComparingTo("-20.00");
    }

    // ---------- contas ----------

    @Test
    void contaArquivadaEDeInvestimentoFicamForaDoSaldoAtual() {
        UUID antiga = cenario.conta("Antiga", "700.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(antiga);
        UUID reserva = cenario.contaDeInvestimento("Reserva", "10000.00");
        naConta("Rendimento", "50.00", 20, DEZEMBRO, reserva);
        naConta("Taxa antiga", "-10.00", 20, DEZEMBRO, antiga);

        SaldosDto dezembro = saldos.executar(DEZEMBRO);

        assertThat(dezembro.saldoAtual()).isEqualByComparingTo("3000.00");
        assertThat(dezembro.totalInvestido()).isEqualByComparingTo("10000.00");
        previsto(dezembro, "3000.00", "0.00", "0.00", "0.00");
    }

    @Test
    void totalInvestidoEOValorAtualEORendimentoSomaSoOsConhecidos() {
        UUID ganhou = cenario.contaDeInvestimento("CDB", "1000.00");
        UUID perdeu = cenario.contaDeInvestimento("Ações", "500.00");
        cenario.contaDeInvestimento("Nunca atualizado", "200.00");
        informar(ganhou, "1030.00");
        informar(perdeu, "400.00");

        SaldosDto dezembro = saldos.executar(DEZEMBRO);

        assertThat(dezembro.totalInvestido()).isEqualByComparingTo("1630.00");
        assertThat(dezembro.rendimentoInvestido()).isEqualByComparingTo("-70.00");
        assertThat(dezembro.saldoAtual()).isEqualByComparingTo("3000.00");
    }

    @Test
    void semValorInformadoNaoHaRendimento() {
        cenario.contaDeInvestimento("CDB", "1000.00");

        SaldosDto dezembro = saldos.executar(DEZEMBRO);

        assertThat(dezembro.rendimentoInvestido()).isNull();
        assertThat(dezembro.temInvestimentos()).isTrue();
    }

    @Test
    void produtoValendoZeroNaoEOMesmoQueNaoTerProduto() {
        assertThat(saldos.executar(DEZEMBRO).temInvestimentos()).isFalse();

        cenario.contaDeInvestimento("CDB", "0.00");

        SaldosDto dezembro = saldos.executar(DEZEMBRO);
        assertThat(dezembro.totalInvestido()).isEqualByComparingTo("0.00");
        assertThat(dezembro.rendimentoInvestido()).isNull();
        assertThat(dezembro.temInvestimentos()).isTrue();
    }

    @Test
    void semNenhumaContaTudoZero() {
        cenario.entrarComo(cenario.bia);

        SaldosDto vazio = saldos.executar(JANEIRO);

        assertThat(vazio.saldoAtual()).isEqualByComparingTo("0.00");
        assertThat(vazio.totalInvestido()).isEqualByComparingTo("0.00");
        previsto(vazio, "0.00", "0.00", "0.00", "0.00");
    }

    @Test
    void nadaDeOutroUsuarioEntraNaSoma() {
        naConta("Aluguel", "-800.00", 20, DEZEMBRO);
        compra("-1200.00", 1, LocalDate.of(2026, 12, 1), DEZEMBRO);
        cenario.entrarComo(cenario.bia);
        cenario.conta("Bia", "50.00");
        cenario.contaDeInvestimento("Bia investe", "20.00");

        SaldosDto daBia = saldos.executar(JANEIRO);
        cenario.entrarComo(cenario.ana);
        SaldosDto daAna = saldos.executar(DEZEMBRO);

        assertThat(daBia.saldoAtual()).isEqualByComparingTo("50.00");
        assertThat(daBia.totalInvestido()).isEqualByComparingTo("20.00");
        previsto(daBia, "50.00", "0.00", "0.00", "0.00");
        previsto(daAna, "1000.00", "0.00", "-800.00", "-1200.00");
    }

    // ---------- auxiliares ----------

    private void informar(UUID produto, String valor) {
        cenario.valoresInformados.salvar(
                ValorInformado.novo(cenario.ana, produto, new BigDecimal(valor), HOJE, cenario.clock));
    }

    private static void previsto(
            SaldosDto saldosDoMes, String saldo, String receitas, String despesas, String faturas) {
        SaldoPrevisto previsto = saldosDoMes.previsto();
        assertThat(previsto.saldo()).as("saldo").isEqualByComparingTo(saldo);
        assertThat(previsto.receitas()).as("receitas").isEqualByComparingTo(receitas);
        assertThat(previsto.despesas()).as("despesas").isEqualByComparingTo(despesas);
        assertThat(previsto.faturas()).as("faturas").isEqualByComparingTo(faturas);
    }

    private UUID naConta(String nome, String valor, int dia, YearMonth inicio) {
        return naConta(nome, valor, dia, inicio, nubank);
    }

    private UUID naConta(String nome, String valor, int dia, YearMonth inicio, UUID conta) {
        Recorrencia recorrencia = recorrencia(nome, valor, conta, null, dia, inicio);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    private UUID noCartao(String nome, String valor, int dia, YearMonth inicio) {
        Recorrencia recorrencia = recorrencia(nome, valor, null, cartao, dia, inicio);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    /** Pelo reconstituir: o caso de uso não aceita início antes do mês atual, e os atrasados precisam dele. */
    private Recorrencia recorrencia(String nome, String valor, UUID conta, UUID doCartao, int dia, YearMonth inicio) {
        BigDecimal reais = new BigDecimal(valor);
        TipoMovimento tipo = reais.signum() > 0 ? TipoMovimento.RECEITA : TipoMovimento.DESPESA;
        return Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                conta,
                doCartao,
                null,
                nome,
                tipo,
                reais,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(dia),
                inicio,
                null,
                CenarioContas.AGORA);
    }

    private UUID guardarCartao() {
        UUID id = UUID.randomUUID();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(10), RegraDeData.diaFixo(17));
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, cenario.ana, "Nubank", nubank, null, regras, DEZEMBRO, false, CenarioContas.AGORA));
        return id;
    }

    private void compra(String valor, int parcelas, LocalDate data, YearMonth fatura) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        cenario.compras.salvar(
                Compra.criar(doCartao, tipo, reais, parcelas, data, null, null, fatura, true, HOJE, cenario.clock));
    }
}
