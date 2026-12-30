package br.com.contai.application.painel.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.painel.dto.PossoComprarDto;
import br.com.contai.application.painel.dto.PossoComprarDto.ParcelasExistentes;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.painel.model.ContaDaCompra.Etapa;
import br.com.contai.domain.painel.model.OpcaoDePagamento;
import br.com.contai.domain.painel.model.RespostaDaCompra;
import br.com.contai.domain.painel.model.RespostaDaCompra.Aviso;
import br.com.contai.domain.painel.model.RespostaDaCompra.Situacao;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * De onde vêm as datas e os números que entram na regra; a regra em si está no AvaliadorDeCompraTest. Hoje é terça,
 * 05/01/2027. A conta foi criada há 10 dias, então o gasto do dia a dia não entra e os saldos são exatos. O Nubank fecha
 * 4 e vence 11: a fatura de janeiro fechou ontem, e a atual é a de fevereiro.
 */
class PossoComprarUseCaseTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 1, 5);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Conta corrente", "1000.00", HOJE.minusDays(10));
    private final UUID nubank = cartao(cenario.ana, 4, "5000.00", false);

    // ---------- em que fatura a compra cai ----------

    @Test
    void antesDoFechamentoCaiNaFaturaQueVaiFechar() {
        salario();
        UUID fechaDepois = cartao(cenario.ana, 6, null, false);

        assertThat(vencimentoDaCompraEm1x(fechaDepois)).isEqualTo("2027-01-11");
    }

    @Test
    void noDiaDoFechamentoCaiNaSeguinte() {
        salario();
        UUID fechaHoje = cartao(cenario.ana, 5, null, false);

        assertThat(vencimentoDaCompraEm1x(fechaHoje)).isEqualTo("2027-02-11");
    }

    @Test
    void comAFaturaAtualPagaCaiNaSeguinte() {
        salario();
        cenario.pagarFatura(nubank, FEVEREIRO);

        assertThat(vencimentoDaCompraEm1x(nubank)).isEqualTo("2027-03-11");
    }

    @Test
    void oVencimentoAjustadoValeParaAParcela() {
        salario();
        Cartao cartao = cenario.cartoes.guardado(nubank).orElseThrow();
        cenario.faturas.salvar(FaturaGravada.nova(cartao, FEVEREIRO, relogio())
                .comAjuste(new AjusteDeDatas(null, LocalDate.of(2027, 2, 25))));

        assertThat(vencimentoDaCompraEm1x(nubank)).isEqualTo("2027-02-25");
    }

    @Test
    void oCreditoDeEstornoAbateAParcela() {
        salario();
        compra(nubank, "80.00", 1, FEVEREIRO);

        OpcaoDePagamento em1x = comprar("1000.00", nubank).opcoes().get(1);

        // Só 920 saem do saldo, mas a parcela pesa inteira na renda
        assertThat(em1x.menorSaldo().valor()).isEqualByComparingTo("80.00");
        assertThat(em1x.percentualDaRenda()).isEqualByComparingTo("25");
        // A conta mostra o que sai de verdade, e por isso fecha: 1.000 − 920 = 80
        Etapa conta = em1x.conta().etapas().getFirst();
        assertThat(conta.compra()).isEqualByComparingTo("920.00");
        assertThat(conta.parcelasPagas()).isEqualTo(1);
        assertThat(conta.faturas()).isEqualByComparingTo("0.00");
        assertThat(conta.sobra()).isEqualByComparingTo("80.00");
    }

    @Test
    void oUltimoVencimentoPodeSerVesperaDeReceber() {
        salario();
        // Em 12x a última fatura vence em 11/01/2028, e o salário novo começa no dia seguinte
        recorrencia(
                "Emprego novo",
                TipoMovimento.RECEITA,
                "4000.00",
                conta,
                null,
                12,
                YearMonth.of(2028, 1),
                YearMonth.of(2028, 1));

        Etapa em12x =
                comprar("999.00", nubank).opcoes().get(12).conta().etapas().getLast();

        assertThat(em12x.ate()).isEqualTo("2028-01-11");
        assertThat(em12x.parcelasPagas()).isEqualTo(12);
        assertThat(em12x.vesperaDeReceber()).isTrue();
    }

    // ---------- atrasados ----------

    @Test
    void despesaEFaturaAtrasadasContamHoje() {
        salario();
        recorrencia("Luz", TipoMovimento.DESPESA, "-150.00", conta, null, 2, DEZEMBRO, DEZEMBRO);
        compra(nubank, "-200.00", 1, DEZEMBRO);

        OpcaoDePagamento aVista = comprar("650.00", null).opcoes().getFirst();
        assertThat(aVista.menorSaldo().valor()).isEqualByComparingTo("0.00");
        assertThat(aVista.cabe()).isTrue();
        assertThat(aVista.conta().etapas().getFirst().despesas()).isEqualByComparingTo("150.00");
        assertThat(aVista.conta().etapas().getFirst().faturas()).isEqualByComparingTo("200.00");
        assertThat(comprar("650.01", null).situacao()).isEqualTo(Situacao.ESPERAR);
    }

    @Test
    void receitaAtrasadaNaoContaEAvisa() {
        salario();
        recorrencia("Freela", TipoMovimento.RECEITA, "500.00", conta, null, 2, DEZEMBRO, DEZEMBRO);

        RespostaDaCompra resposta = comprar("1000.01", null);

        assertThat(resposta.situacao()).isEqualTo(Situacao.ESPERAR);
        assertThat(resposta.avisos()).containsExactly(Aviso.RECEITA_ATRASADA);
        assertThat(resposta.opcoes().getFirst().conta().etapas().getFirst().receitas())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void receitaDeHojeConta() {
        salario();
        recorrencia("Freela", TipoMovimento.RECEITA, "500.00", conta, null, 5, JANEIRO, JANEIRO);

        RespostaDaCompra resposta = comprar("1500.00", null);

        assertThat(resposta.situacao()).isEqualTo(Situacao.SO_MOSTRA);
        assertThat(resposta.avisos()).isEmpty();
    }

    @Test
    void recorrenciaEmContaArquivadaFicaDeForaDaProjecaoEDaRenda() {
        UUID antiga = cenario.conta("Antiga", "0.00", HOJE.minusDays(10));
        recorrencia("Salário antigo", TipoMovimento.RECEITA, "4000.00", antiga, null, 20, JANEIRO, null);
        arquivar(antiga);

        assertThat(comprar("100.00", null).situacao()).isEqualTo(Situacao.SEM_RENDA);
    }

    // ---------- considerado ----------

    @Test
    void rendaEDespesasFixasSaoAsMensaisEmAndamento() {
        salario();
        recorrencia("Aluguel", TipoMovimento.DESPESA, "-800.00", conta, null, 10, JANEIRO, null);
        recorrencia("Streaming", TipoMovimento.DESPESA, "-40.00", null, nubank, 15, JANEIRO, null);
        recorrencia("Encerrado", TipoMovimento.RECEITA, "900.00", conta, null, 10, DEZEMBRO, DEZEMBRO);
        recorrencia("Futuro", TipoMovimento.RECEITA, "700.00", conta, null, 10, FEVEREIRO, null);
        cenario.recorrencias.salvar(
                montar("13º", TipoMovimento.RECEITA, "4000.00", conta, null, 20, JANEIRO, null, Frequencia.ANUAL, 12));

        PossoComprarDto.Considerado considerado =
                caso().executar(new BigDecimal("100.00"), null, 12, nubank).considerado();

        assertThat(considerado.saldoAtual()).isEqualByComparingTo("1000.00");
        assertThat(considerado.fixas().renda()).isEqualByComparingTo("4000.00");
        assertThat(considerado.fixas().despesas()).isEqualByComparingTo("840.00");
        assertThat(considerado.diasDeUso()).isEqualTo(10);
        assertThat(considerado.gasto()).isNull();
    }

    @Test
    void parcelasDeTodosOsCartoesPesamNaRendaELimiteESoDoEscolhido() {
        salario();
        UUID itau = cartao(cenario.ana, 4, null, false);
        compra(nubank, "-600.00", 2, JANEIRO);
        compra(itau, "-900.00", 3, JANEIRO);
        compra(itau, "-77.00", 1, FEVEREIRO); // não é parcelada: já está no gasto do dia a dia

        PossoComprarDto dto = caso().executar(new BigDecimal("400.00"), null, 12, nubank);

        assertThat(dto.considerado().parcelasExistentes())
                .isEqualTo(new ParcelasExistentes(FEVEREIRO, new BigDecimal("600.00")));
        assertThat(dto.considerado().limiteDisponivel()).isEqualByComparingTo("4400.00");
        // Fevereiro: 600 + 400 = 1.000 de 4.000
        assertThat(dto.resposta().opcoes().get(1).percentualDaRenda()).isEqualByComparingTo("25");
    }

    @Test
    void comAFaturaDoMesPagaAsParcelasSaoAsDaFaturaEmQueACompraEntraria() {
        salario();
        UUID fechaAmanha = cartao(cenario.ana, 6, "5000.00", false);
        compra(fechaAmanha, "-600.00", 2, JANEIRO);
        cenario.pagarFatura(fechaAmanha, JANEIRO);

        PossoComprarDto dto = caso().executar(new BigDecimal("400.00"), null, 12, fechaAmanha);

        assertThat(dto.considerado().parcelasExistentes())
                .isEqualTo(new ParcelasExistentes(FEVEREIRO, new BigDecimal("300.00")));
        assertThat(dto.considerado().limiteDisponivel()).isEqualByComparingTo("4700.00");
        // 300 + 400 = 700 de 4.000
        assertThat(dto.resposta().opcoes().get(1).percentualDaRenda()).isEqualByComparingTo("17.5");
    }

    @Test
    void parcelaDeFaturaPagaNaoPesaMais() {
        salario();
        UUID itau = cartao(cenario.ana, 4, null, false);
        compra(itau, "-600.00", 2, FEVEREIRO);
        cenario.pagarFatura(itau, FEVEREIRO);

        PossoComprarDto dto = caso().executar(new BigDecimal("400.00"), null, 1, nubank);

        assertThat(dto.considerado().parcelasExistentes())
                .isEqualTo(new ParcelasExistentes(FEVEREIRO, new BigDecimal("0.00")));
        assertThat(dto.resposta().opcoes().get(1).percentualDaRenda()).isEqualByComparingTo("10");
    }

    @Test
    void semCartaoNaoHaParcelasParaExplicar() {
        salario();
        compra(nubank, "-600.00", 2, FEVEREIRO);

        PossoComprarDto dto = caso().executar(new BigDecimal("400.00"), null, 12, null);

        assertThat(dto.considerado().parcelasExistentes()).isNull();
    }

    @Test
    void saldoDeInvestimentoNaoEDinheiroDisponivel() {
        salario();
        cenario.contaDeInvestimento("Reserva", "50000.00");

        assertThat(comprar("1000.01", null).situacao()).isEqualTo(Situacao.ESPERAR);
    }

    @Test
    void aContaMaisAntigaContaMesmoArquivadaEOGastoComecaNela() {
        salario();
        UUID antiga = cenario.conta("Antiga", "0.00", HOJE.minusDays(40));
        arquivar(antiga);
        despesa("-40.00", HOJE.minusDays(20));

        PossoComprarDto dto = caso().executar(new BigDecimal("100.00"), null, 12, null);

        assertThat(dto.considerado().diasDeUso()).isEqualTo(40);
        assertThat(dto.considerado().gasto().porDia()).isEqualByComparingTo("1");
        assertThat(dto.resposta().situacao()).isEqualTo(Situacao.RECOMENDA);
        assertThat(dto.resposta().avisos()).containsExactly(Aviso.POUCO_USO, Aviso.GASTO_BAIXO);
    }

    // ---------- parâmetros ----------

    @Test
    void semCartaoSoAVistaEComCartaoAteOMaximoPedido() {
        salario();

        assertThat(comprar("100.00", null).opcoes()).hasSize(1);
        assertThat(caso().executar(new BigDecimal("100.00"), null, 3, nubank)
                        .resposta()
                        .opcoes())
                .extracting(OpcaoDePagamento::parcelas)
                .containsExactly(0, 1, 2, 3);
    }

    @Test
    void parcelaComMenosDeUmCentavoNaoVem() {
        salario();

        assertThat(comprar("0.05", nubank).opcoes()).hasSize(6);
    }

    @Test
    void valoresInvalidosSaoRecusados() {
        recusa("0.00", null, "maior que zero");
        recusa("100.00", "0", "maior que zero");
        recusa("100.00", "100.01", "não pode ser maior");
        assertThat(caso().executar(new BigDecimal("100"), new BigDecimal("100.00"), 1, null))
                .isNotNull();
    }

    @Test
    void cartaoArquivadoERecusado() {
        UUID arquivado = cartao(cenario.ana, 4, null, true);

        assertThatThrownBy(() -> comprar("100.00", arquivado)).isInstanceOf(RegraDeNegocioException.class);
    }

    // ---------- isolamento e gravação ----------

    @Test
    void cartaoDeOutraPessoaNaoExisteMesmoComValorInvalido() {
        UUID daBia = cartao(cenario.bia, 4, null, false);

        assertThatThrownBy(() -> comprar("0.00", daBia)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void nadaEGravado() {
        salario();
        compra(nubank, "-600.00", 2, JANEIRO);

        comprar("400.00", nubank);

        assertThat(cenario.compras.listarPorCartao(nubank, cenario.ana)).hasSize(1);
    }

    // ---------- montagem ----------

    private PossoComprarUseCase caso() {
        return new PossoComprarUseCase(
                cenario.cartoesDoUsuario,
                cenario.contas,
                cenario.lancamentos,
                new CompromissosPendentes(
                        cenario.recorrencias,
                        cenario.ocorrencias,
                        cenario.cartoes,
                        cenario.compras,
                        cenario.faturas,
                        cenario.usuarioLogado),
                cenario.usuarioLogado,
                new Calendario(relogio()),
                relogio(),
                new BigDecimal("0.1365"));
    }

    private static Clock relogio() {
        return Clock.fixed(Instant.parse("2027-01-05T15:00:00Z"), ZoneOffset.UTC);
    }

    private RespostaDaCompra comprar(String valor, UUID cartao) {
        return caso().executar(new BigDecimal(valor), null, 12, cartao).resposta();
    }

    private void recusa(String valor, String aVista, String mensagem) {
        BigDecimal precoAVista = aVista == null ? null : new BigDecimal(aVista);
        assertThatThrownBy(() -> caso().executar(new BigDecimal(valor), precoAVista, 12, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining(mensagem);
    }

    /**
     * O dia em que a compra em 1x sai do saldo. Sem outros movimentos, o saldo fica parado em 1.000 até a fatura, e uma
     * compra de 1.000 o zera: a sobra por dia também é zero, e a data dela é a do vencimento.
     */
    private LocalDate vencimentoDaCompraEm1x(UUID cartao) {
        OpcaoDePagamento em1x = comprar("1000.00", cartao).opcoes().get(1);
        assertThat(em1x.sobraPorDia().valor()).isEqualByComparingTo("0");
        return em1x.sobraPorDia().ate();
    }

    /** 4.000 por mês de renda sem nenhum movimento: a única ocorrência, a de janeiro, foi pulada. */
    private void salario() {
        UUID id = recorrencia("Salário", TipoMovimento.RECEITA, "4000.00", conta, null, 20, JANEIRO, JANEIRO);
        Ocorrencia ocorrencia = Ocorrencia.nova(cenario.ana, id, JANEIRO, relogio());
        ocorrencia.pular();
        cenario.ocorrencias.salvar(ocorrencia);
    }

    private UUID recorrencia(
            String nome,
            TipoMovimento tipo,
            String valor,
            UUID naConta,
            UUID noCartao,
            int dia,
            YearMonth inicio,
            YearMonth fim) {
        Recorrencia recorrencia =
                montar(nome, tipo, valor, naConta, noCartao, dia, inicio, fim, Frequencia.MENSAL, null);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    /** Pelo reconstituir, que aceita as que já estão atrasadas. */
    private Recorrencia montar(
            String nome,
            TipoMovimento tipo,
            String valor,
            UUID naConta,
            UUID noCartao,
            int dia,
            YearMonth inicio,
            YearMonth fim,
            Frequencia frequencia,
            Integer mesDoAno) {
        return Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                naConta,
                noCartao,
                null,
                nome,
                tipo,
                new BigDecimal(valor),
                frequencia,
                mesDoAno,
                RegraDeData.diaFixo(dia),
                inicio,
                fim,
                CenarioContas.AGORA);
    }

    private UUID cartao(UUID dono, int fecha, String limite, boolean arquivado) {
        UUID id = UUID.randomUUID();
        cenario.cartoes.salvar(Cartao.reconstituir(
                id,
                dono,
                "Cartão",
                conta,
                limite == null ? null : new BigDecimal(limite),
                new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(11)),
                DEZEMBRO,
                arquivado,
                CenarioContas.AGORA));
        return id;
    }

    private void compra(UUID cartao, String valor, int parcelas, YearMonth fatura) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        cenario.compras.salvar(Compra.criar(
                doCartao, tipo, reais, parcelas, HOJE.minusDays(2), null, null, fatura, true, HOJE, relogio()));
    }

    private void despesa(String valor, LocalDate data) {
        cenario.lancamentos.salvar(Lancamento.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                conta,
                TipoLancamento.DESPESA,
                new BigDecimal(valor),
                data,
                null,
                null,
                null,
                false,
                CenarioContas.AGORA));
    }

    private void arquivar(UUID contaId) {
        Conta guardada = cenario.contas.guardada(contaId).orElseThrow();
        guardada.arquivar();
        cenario.contas.salvar(guardada);
    }
}
