package br.com.contai.domain.painel.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import br.com.contai.domain.painel.model.ContaDaCompra.Etapa;
import br.com.contai.domain.painel.model.FormaNoCartao.Parcela;
import br.com.contai.domain.painel.model.Movimento.Tipo;
import br.com.contai.domain.painel.model.OpcaoDePagamento.Impedimento;
import br.com.contai.domain.painel.model.RespostaDaCompra.Aviso;
import br.com.contai.domain.painel.model.RespostaDaCompra.Situacao;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * O cenário de referência da issue #322, com as entradas já com data, sem dia útil. Hoje é 05/01/2027: saldo de 1.800,
 * receita de 4.000 todo dia 7, despesas de 1.200 no dia 10 e de 300 no dia 15, parcelas de 300 até março e gasto do dia
 * a dia de 1.500 por mês. A fatura vence todo dia 11, e a compra de hoje cai na de fevereiro.
 */
class AvaliadorDeCompraTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 1, 5);
    private static final LocalDate FIM_DOS_MOVIMENTOS = HOJE.plusDays(420);

    private final Cenario cenario = new Cenario();

    // ---------- cenário de referência ----------

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "0,  -249.32, 2027-01-06, -,    SALDO",
                "1,  1241.10, 2027-03-06, 57.5, RENDA",
                "2,  1750.68, 2027-01-06, 32.5, RENDA",
                "3,  1750.68, 2027-01-06, 24.2, -"
            })
    void tabelaDaCompraDe2000(
            int parcelas, String menorSaldo, LocalDate data, BigDecimal renda, Impedimento impedimento) {
        OpcaoDePagamento opcao = cenario.comprar("2000.00").opcoes().get(parcelas);

        assertThat(opcao.parcelas()).isEqualTo(parcelas);
        assertThat(reais(opcao.menorSaldo().valor())).isEqualTo(menorSaldo);
        assertThat(opcao.menorSaldo().data()).isEqualTo(data);
        assertThat(opcao.percentualDaRenda()).isEqualTo(renda);
        assertThat(opcao.impedimento()).isEqualTo(impedimento);
    }

    @Test
    void compraDe2000Em3VezesTemSobraEParcelasDoExemplo() {
        RespostaDaCompra resposta = cenario.comprar("2000.00");
        OpcaoDePagamento recomendada = resposta.recomendada();

        assertThat(resposta.situacao()).isEqualTo(Situacao.RECOMENDA);
        assertThat(recomendada.parcelas()).isEqualTo(3);
        assertThat(recomendada.valorDaPrimeiraParcela()).isEqualByComparingTo("666.68");
        assertThat(recomendada.valorDasDemais()).isEqualByComparingTo("666.66");
        assertThat(recomendada.sobraPorDia().valor().setScale(2, RoundingMode.DOWN))
                .isEqualByComparingTo("73.55");
        assertThat(recomendada.sobraPorDia().ate()).isEqualTo("2027-05-06");
        assertThat(recomendada.apertada()).isFalse();
        assertThat(resposta.avisos()).isEmpty();
        assertThat(resposta.opcoes())
                .extracting(OpcaoDePagamento::parcelas)
                .containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
    }

    @Test
    void compraPequenaEAVista() {
        assertThat(cenario.comprar("300.00").recomendada().parcelas()).isZero();
    }

    @Test
    void aVistaApertadaPassaParaOMenorNumeroDeParcelasQueCabe() {
        RespostaDaCompra resposta = cenario.comprar("1700.00");
        OpcaoDePagamento aVista = resposta.opcoes().getFirst();

        assertThat(aVista.cabe()).isTrue();
        assertThat(aVista.apertada()).isTrue();
        assertThat(reais(aVista.menorSaldo().valor())).isEqualTo("50.68");
        assertThat(resposta.recomendada().parcelas()).isEqualTo(2);
    }

    @Test
    void compraQueNaoCabeEsperaEOLimiteEOUltimoTeste() {
        RespostaDaCompra resposta = cenario.comprar("9000.00");

        assertThat(resposta.situacao()).isEqualTo(Situacao.ESPERAR);
        assertThat(resposta.recomendada()).isNull();
        assertThat(resposta.opcoes().get(7).impedimento()).isEqualTo(Impedimento.SALDO);
        assertThat(resposta.opcoes().get(8).impedimento()).isEqualTo(Impedimento.RENDA);
        assertThat(resposta.opcoes().get(12).impedimento()).isEqualTo(Impedimento.LIMITE);
    }

    // ---------- situações ----------

    @Test
    void semRendaNaoTemOpcoes() {
        cenario.renda = BigDecimal.ZERO;

        RespostaDaCompra resposta = cenario.comprar("300.00");

        assertThat(resposta.situacao()).isEqualTo(Situacao.SEM_RENDA);
        assertThat(resposta.opcoes()).isEmpty();
        assertThat(resposta.recomendada()).isNull();
    }

    @Test
    void contaNegativaSemACompraDizODiaDoMenorSaldo() {
        cenario.saldo = new BigDecimal("49.31");

        RespostaDaCompra resposta = cenario.comprar("300.00");

        assertThat(resposta.situacao()).isEqualTo(Situacao.CONTA_NEGATIVA);
        assertThat(resposta.contaNegativaEm()).isEqualTo("2027-01-06");
        assertThat(resposta.recomendada()).isNull();
        assertThat(resposta.cabeAVistaEm()).isNull();
        assertThat(resposta.opcoes()).noneMatch(OpcaoDePagamento::cabe);
    }

    @Test
    void contaNegativaEEsperarValemMesmoComPoucoUso() {
        cenario.diasDeUso = 10;
        assertThat(cenario.comprar("9000.00").situacao()).isEqualTo(Situacao.ESPERAR);

        cenario.saldo = new BigDecimal("-0.01");
        assertThat(cenario.comprar("300.00").situacao()).isEqualTo(Situacao.CONTA_NEGATIVA);
    }

    @Test
    void com29DiasSoMostraSemGastoSemApertoESemData() {
        cenario.diasDeUso = 29;

        // Com o gasto, sobrariam 50,68 e ficaria apertada: ver aVistaApertada...
        RespostaDaCompra mostra = cenario.comprar("1800.00");
        assertThat(mostra.situacao()).isEqualTo(Situacao.SO_MOSTRA);
        assertThat(mostra.recomendada().parcelas()).isZero();
        assertThat(mostra.recomendada().menorSaldo().valor()).isEqualByComparingTo("0");
        assertThat(mostra.opcoes()).noneMatch(OpcaoDePagamento::apertada);
        assertThat(mostra.avisos()).isEmpty();

        assertThat(cenario.comprar("9000.00").cabeAVistaEm()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"29, SO_MOSTRA, false", "30, RECOMENDA, true", "89, RECOMENDA, true", "90, RECOMENDA, false"})
    void limitesDosDiasDeUso(int dias, Situacao situacao, boolean poucoUso) {
        cenario.diasDeUso = dias;

        RespostaDaCompra resposta = cenario.comprar("300.00");

        assertThat(resposta.situacao()).isEqualTo(situacao);
        assertThat(resposta.avisos().contains(Aviso.POUCO_USO)).isEqualTo(poucoUso);
    }

    // ---------- impedimentos, nos limites exatos ----------

    @Test
    void saldoZeroCabeEUmCentavoNegativoNao() {
        cenario.semGasto();

        assertThat(cenario.comprar("1800.00").opcoes().getFirst().impedimento()).isNull();
        assertThat(cenario.comprar("1800.01").opcoes().getFirst().impedimento()).isEqualTo(Impedimento.SALDO);
    }

    @Test
    void aDizimaDaMediaNaoDeixaNegativoUmSaldoQueDaZero() {
        // 100,00 em 90 dias: a média é uma dízima, e no 90º dia o gasto soma exatamente 100,00
        cenario.gasto = new GastoDoDiaADia(new BigDecimal("100.00"), 90);
        cenario.movimentos = List.of();
        cenario.maximoDeParcelas = 0;

        assertThat(cenario.comprar("1700.00").opcoes().getFirst().impedimento()).isNull();
        assertThat(cenario.comprar("1700.01").opcoes().getFirst().impedimento()).isEqualTo(Impedimento.SALDO);
    }

    @Test
    void trintaPorCentoDaRendaCabeEUmCentavoAcimaNao() {
        // Fevereiro já tem 300 de parcelas: cabem mais 900 dos 1.200
        OpcaoDePagamento exata = cenario.comprar("900.00").opcoes().get(1);
        assertThat(exata.impedimento()).isNull();
        assertThat(exata.percentualDaRenda()).isEqualByComparingTo("30");

        OpcaoDePagamento acima = cenario.comprar("900.01").opcoes().get(1);
        assertThat(acima.impedimento()).isEqualTo(Impedimento.RENDA);
        assertThat(acima.percentualDaRenda()).isEqualByComparingTo("30.1");
    }

    @Test
    void oTotalIgualAoLimiteCabeEUmCentavoAcimaNao() {
        cenario.limite = new BigDecimal("600.00");
        assertThat(cenario.comprar("600.00").opcoes().get(3).impedimento()).isNull();
        assertThat(cenario.comprar("600.01").opcoes().get(3).impedimento()).isEqualTo(Impedimento.LIMITE);

        cenario.limite = null;
        assertThat(cenario.comprar("600.01").opcoes().get(3).impedimento()).isNull();
    }

    @Test
    void oLimiteNaoValeParaAVista() {
        cenario.limite = BigDecimal.ZERO;

        assertThat(cenario.comprar("300.00").recomendada().parcelas()).isZero();
    }

    @Test
    void setediasDeGastoDeFolgaNaoEApertadaEUmCentavoAMenosE() {
        // 10,00 por dia: a folga é 70,00, e o menor saldo é o do dia 06, já com um dia de gasto
        cenario.gasto = new GastoDoDiaADia(new BigDecimal("900.00"), 90);

        assertThat(cenario.comprar("1720.00").opcoes().getFirst().apertada()).isFalse();
        assertThat(cenario.comprar("1720.01").opcoes().getFirst().apertada()).isTrue();
    }

    // ---------- escolha ----------

    @Test
    void todasApertadasEscolheADeMaiorMenorSaldo() {
        // Sem a compra, o menor saldo já é de 200 menos um dia de gasto: nenhuma opção tem folga
        cenario.saldo = new BigDecimal("200.00");

        RespostaDaCompra resposta = cenario.comprar("100.00");

        assertThat(resposta.opcoes()).allMatch(o -> o.cabe() && o.apertada());
        // Parcelar não mexe no dia 06; no empate entre 1x e 12x, a com menos parcelas
        assertThat(resposta.recomendada().parcelas()).isEqualTo(1);
        assertThat(resposta.situacao()).isEqualTo(Situacao.RECOMENDA);
        assertThat(resposta.avisos()).containsExactly(Aviso.APERTADO);
    }

    @Test
    void semCartaoSoTemAVista() {
        cenario.maximoDeParcelas = 0;

        RespostaDaCompra resposta = cenario.comprar("300.00");

        assertThat(resposta.opcoes()).extracting(OpcaoDePagamento::parcelas).containsExactly(0);
    }

    // ---------- esperar ----------

    @Test
    void cabeAVistaEmEOPrimeiroDiaEmQueOSaldoAguentaDaliEmDiante() {
        cenario.maximoDeParcelas = 0;

        // Sem gasto, o saldo na véspera do salário sobe 2.500 por mês, e 2.200 enquanto há parcelas
        cenario.semGasto();
        RespostaDaCompra resposta = cenario.comprar("4000.00");

        // 07/02: 1.800 + 4.000 − 1.200 − 300 − 300 + 4.000 = 8.000. Em 07/01 há 5.800, mas em 15/01 já são 4.000
        assertThat(resposta.situacao()).isEqualTo(Situacao.ESPERAR);
        assertThat(resposta.cabeAVistaEm()).isEqualTo("2027-01-07");
        assertThat(cenario.comprar("4000.01").cabeAVistaEm()).isEqualTo("2027-02-07");
    }

    @Test
    void semDataEmSeisMesesVemNulo() {
        assertThat(cenario.comprar("90000.00").cabeAVistaEm()).isNull();
    }

    @Test
    void aDataUsaOPrecoAVista() {
        cenario.maximoDeParcelas = 0;
        cenario.semGasto();

        assertThat(cenario.comprar("4500.00", "4000.00").cabeAVistaEm()).isEqualTo("2027-01-07");
    }

    // ---------- avisos ----------

    @Test
    void gastoAbaixoDe10PorCentoDaRendaAvisa() {
        cenario.gasto = porMes("400.00");
        assertThat(cenario.comprar("300.00").avisos()).isEmpty();

        cenario.gasto = porMes("399.99");
        assertThat(cenario.comprar("300.00").avisos()).containsExactly(Aviso.GASTO_BAIXO);

        cenario.diasDeUso = 29;
        assertThat(cenario.comprar("300.00").avisos()).isEmpty();
    }

    @Test
    void receitaAtrasadaAvisaEmQualquerSituacao() {
        cenario.receitaAtrasada = true;
        assertThat(cenario.comprar("300.00").avisos()).containsExactly(Aviso.RECEITA_ATRASADA);
        assertThat(cenario.comprar("9000.00").avisos()).containsExactly(Aviso.RECEITA_ATRASADA);

        cenario.renda = BigDecimal.ZERO;
        assertThat(cenario.comprar("300.00").avisos()).contains(Aviso.RECEITA_ATRASADA);
    }

    // ---------- conta ----------

    @Test
    void oDiaMaisApertadoEntraNaContaQuandoNaoEUmaDasDatasEmComum() {
        ContaDaCompra em1x = cenario.comprar("2000.00").opcoes().get(1).conta();
        ContaDaCompra em3x = cenario.comprar("2000.00").opcoes().get(3).conta();

        // A primeira parcela vence em 11/02, e o salário seguinte cai em 07/03
        assertThat(em3x.etapas()).extracting(Etapa::ate).containsExactly(dia(1, 6), dia(3, 6));
        assertThat(em1x.etapas()).extracting(Etapa::ate).containsExactly(dia(1, 6), dia(3, 6));

        cenario.movimentos.add(new Movimento(dia(4, 6), new BigDecimal("-5000.00"), Tipo.DESPESA));
        OpcaoDePagamento comIpva = cenario.comprar("300.00").opcoes().get(1);
        assertThat(comIpva.menorSaldo().data()).isEqualTo(dia(4, 6));
        assertThat(comIpva.conta().etapas()).extracting(Etapa::ate).containsExactly(dia(1, 6), dia(3, 6), dia(4, 6));
        assertThat(reais(comIpva.menorSaldo().valor()))
                .isEqualTo(comIpva.conta().etapas().getLast().sobra().toString());
    }

    @Test
    void comOGastoConhecidoCadaEtapaDescontaODela() {
        List<Etapa> etapas = cenario.comprar("2000.00").opcoes().get(1).conta().etapas();

        // Um dia de gasto, e depois mais 59
        assertThat(etapas.getFirst().gastoDoDiaADia()).isEqualByComparingTo("49.32");
        assertThat(etapas.getFirst().sobra()).isEqualByComparingTo("1750.68");
        Etapa segunda = etapas.getLast();
        assertThat(segunda.receitas()).isEqualByComparingTo("8000.00");
        assertThat(segunda.despesas()).isEqualByComparingTo("3000.00");
        assertThat(segunda.faturas()).isEqualByComparingTo("600.00");
        assertThat(segunda.compra()).isEqualByComparingTo("2000.00");
        assertThat(segunda.gastoDoDiaADia()).isEqualByComparingTo("2909.58");
        assertThat(segunda.sobra()).isEqualByComparingTo("1241.10");
    }

    @Test
    void comImpedimentoDeSaldoAContaPassaPeloMenorSaldoMesmoComPoucoUso() {
        cenario.diasDeUso = 10;

        OpcaoDePagamento aVista = cenario.comprar("2000.00").opcoes().getFirst();

        assertThat(aVista.impedimento()).isEqualTo(Impedimento.SALDO);
        Etapa primeira = aVista.conta().etapas().getFirst();
        assertThat(primeira.ate()).isEqualTo(aVista.menorSaldo().data()).isEqualTo(dia(1, 6));
        assertThat(primeira.sobra()).isEqualByComparingTo("-200.00");
        assertThat(primeira.gastoDoDiaADia()).isNull();
    }

    @Test
    void semCartaoAContaParaNaVesperaDeReceber() {
        cenario.maximoDeParcelas = 0;

        assertThat(cenario.comprar("300.00").opcoes().getFirst().conta().etapas())
                .extracting(Etapa::ate)
                .containsExactly(dia(1, 6));
    }

    @Test
    void semReceitaPrevistaASegundaDataEOVencimentoDaPrimeiraParcela() {
        cenario.semGasto();
        cenario.movimentos = List.of();
        cenario.maximoDeParcelas = 1;

        // 90 dias depois, sem nada para entrar, é o menor saldo
        assertThat(cenario.comprar("300.00").opcoes().get(1).conta().etapas())
                .extracting(Etapa::ate)
                .containsExactly(dia(2, 11), HOJE.plusDays(90));
    }

    @Test
    void aContaFechaNosCentavosENasMesmasDatasEmTodasAsOpcoes() {
        Random sorteio = new Random(335);
        for (int i = 0; i < 1000; i++) {
            Cenario sorteado = Cenario.sorteado(sorteio);
            boolean conheceOGasto = i % 2 == 0;
            sorteado.diasDeUso = conheceOGasto ? 60 : 10;
            BigDecimal valor = BigDecimal.valueOf(1 + sorteio.nextInt(1_000_000), 2);
            for (OpcaoDePagamento opcao : sorteado.comprar(valor.toString()).opcoes()) {
                ContaDaCompra conta = opcao.conta();
                String caso = "cenário %d, %dx".formatted(i, opcao.parcelas());
                assertThat(conta.etapas()).as(caso).extracting(Etapa::ate).contains(dia(1, 6), dia(3, 6));

                BigDecimal saldo = sorteado.saldo;
                BigDecimal compra = BigDecimal.ZERO;
                for (Etapa etapa : conta.etapas()) {
                    BigDecimal gasto = conheceOGasto ? etapa.gastoDoDiaADia() : BigDecimal.ZERO;
                    saldo = saldo.add(etapa.receitas())
                            .subtract(etapa.despesas())
                            .subtract(etapa.faturas())
                            .subtract(etapa.compra())
                            .subtract(gasto);
                    compra = compra.add(etapa.compra());
                    assertThat(etapa.sobra()).as(caso).isEqualByComparingTo(saldo);
                    assertThat(etapa.sobra().scale()).as(caso).isEqualTo(2);
                    assertThat(gasto).as(caso).isNotNegative();
                    assertThat(etapa.gastoDoDiaADia() == null).as(caso).isEqualTo(!conheceOGasto);
                }
                assertThat(compra.add(conta.faltaPagar())).as(caso).isEqualByComparingTo(valor);

                boolean noMenorSaldo = conheceOGasto || opcao.impedimento() == Impedimento.SALDO;
                LocalDate aperto = noMenorSaldo
                        ? opcao.menorSaldo().data()
                        : opcao.sobraPorDia().ate();
                BigDecimal sobra = conta.etapas().stream()
                        .filter(e -> e.ate().equals(aperto))
                        .findFirst()
                        .orElseThrow()
                        .sobra();
                if (noMenorSaldo) {
                    assertThat(sobra.toString())
                            .as(caso)
                            .isEqualTo(reais(opcao.menorSaldo().valor()));
                } else {
                    long dias = ChronoUnit.DAYS.between(HOJE, aperto);
                    assertThat(sobra.divide(BigDecimal.valueOf(dias), 30, RoundingMode.FLOOR))
                            .as(caso)
                            .isEqualByComparingTo(opcao.sobraPorDia().valor());
                }
            }
        }
    }

    @Test
    void noEmpateDoMenorSaldoValeADataMaisTarde() {
        cenario.semGasto();
        cenario.movimentos = List.of();
        cenario.maximoDeParcelas = 0;

        OpcaoDePagamento aVista = cenario.comprar("300.00").opcoes().getFirst();

        assertThat(aVista.menorSaldo().data()).isEqualTo(HOJE.plusDays(90));
    }

    // ---------- rendimento ----------

    @Test
    void valorPresenteFicaPertoDoExemploDoArtigo() {
        List<Parcela> parcelas = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            LocalDate vencimento = HOJE.plusDays(Math.round(30.4 * i));
            parcelas.add(new Parcela(YearMonth.from(vencimento), vencimento, new BigDecimal("2500.00")));
        }

        assertThat(ValorPresente.de(parcelas, new BigDecimal("0.1365"), HOJE))
                .isCloseTo(new BigDecimal("28640"), within(new BigDecimal("10")));
    }

    @Test
    void rendimentoUsaAMaisLongaQueCabeESoVemComAVista() {
        assertThat(cenario.comprar("1000.00").rendimentoParcelando().parcelas()).isEqualTo(12);
        assertThat(cenario.comprar("1000.00").rendimentoParcelando().valor())
                .isBetween(new BigDecimal("50"), new BigDecimal("75"));
        assertThat(cenario.comprar("2000.00").rendimentoParcelando()).isNull();
    }

    @Test
    void rendimentoMenorQueUmRealOuComDescontoMelhorVemNulo() {
        assertThat(cenario.comprar("10.00").rendimentoParcelando()).isNull();
        assertThat(cenario.comprar("1000.00", "900.00").rendimentoParcelando()).isNull();
        cenario.limite = BigDecimal.ZERO;
        assertThat(cenario.comprar("1000.00").rendimentoParcelando()).isNull();
    }

    // ---------- propriedades ----------

    /** Só valores que dividem exato de 1x a 12x: com sobra de centavos, a primeira parcela pode cair com o valor maior. */
    private static final BigDecimal DIVIDE_EXATO = new BigDecimal("277.20");

    @Test
    void compraMaiorNuncaRecebeRespostaMaisFolgada() {
        Random sorteio = new Random(322);
        for (int i = 0; i < 400; i++) {
            Cenario sorteado = Cenario.sorteado(sorteio);
            int folgaAnterior = Integer.MAX_VALUE;
            for (int vezes = 1; vezes <= 40; vezes += 3) {
                RespostaDaCompra resposta = sorteado.comprar(
                        DIVIDE_EXATO.multiply(BigDecimal.valueOf(vezes)).toString());
                int folga = folga(resposta);
                assertThat(folga).as("cenário %d, %dx o valor", i, vezes).isLessThanOrEqualTo(folgaAnterior);
                folgaAnterior = folga;
            }
        }
    }

    /** Quanto menos parcelas a recomendada tem, mais folgada; apertada é pior que qualquer uma com folga. */
    private static int folga(RespostaDaCompra resposta) {
        if (resposta.recomendada() == null) {
            return 0;
        }
        return resposta.recomendada().apertada()
                ? 1
                : 20 - resposta.recomendada().parcelas();
    }

    @Test
    void temSaldoSeESomenteSeASobraPorDiaCobreOGasto() {
        Random sorteio = new Random(2027);
        int comSaldo = 0;
        int semSaldo = 0;
        for (int i = 0; i < 1500; i++) {
            Cenario sorteado = Cenario.sorteado(sorteio);
            BigDecimal valor = BigDecimal.valueOf(1 + sorteio.nextInt(1_000_000), 2);
            for (OpcaoDePagamento opcao : sorteado.comprar(valor.toString()).opcoes()) {
                BigDecimal saldoDeHoje = opcao.parcelas() == 0 ? sorteado.saldo.subtract(valor) : sorteado.saldo;
                boolean cobre = saldoDeHoje.signum() >= 0
                        && opcao.sobraPorDia().valor().compareTo(sorteado.gasto.porDia()) >= 0;
                assertThat(opcao.impedimento() != Impedimento.SALDO)
                        .as("cenário %d, %dx", i, opcao.parcelas())
                        .isEqualTo(cobre);
                comSaldo += cobre ? 1 : 0;
                semSaldo += cobre ? 0 : 1;
            }
        }
        assertThat(comSaldo).isGreaterThan(1000);
        assertThat(semSaldo).isGreaterThan(1000);
    }

    // ---------- montagem ----------

    private static LocalDate dia(int mes, int dia) {
        return LocalDate.of(2027, mes, dia);
    }

    private static String reais(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toString();
    }

    private static GastoDoDiaADia porMes(String valor) {
        return new GastoDoDiaADia(new BigDecimal(valor).multiply(BigDecimal.valueOf(12)), 365);
    }

    private static class Cenario {

        BigDecimal saldo = new BigDecimal("1800.00");
        BigDecimal renda = new BigDecimal("4000.00");
        int diasDeUso = 180;
        GastoDoDiaADia gasto = porMes("1500.00");
        boolean receitaAtrasada;
        BigDecimal limite = new BigDecimal("7100.00");
        int maximoDeParcelas = 12;
        Map<YearMonth, BigDecimal> existentes = new HashMap<>();
        List<Movimento> movimentos;

        Cenario() {
            this("4000.00", "1200.00", "300.00", "300.00", 3);
        }

        private Cenario(String receita, String aluguel, String outra, String parcela, int mesesDeParcela) {
            renda = new BigDecimal(receita);
            movimentos = new ArrayList<>();
            for (LocalDate dia = HOJE; !dia.isAfter(FIM_DOS_MOVIMENTOS); dia = dia.plusDays(1)) {
                switch (dia.getDayOfMonth()) {
                    case 7 -> movimentos.add(new Movimento(dia, renda, Tipo.RECEITA));
                    case 10 -> movimentos.add(new Movimento(dia, new BigDecimal(aluguel).negate(), Tipo.DESPESA));
                    case 15 -> movimentos.add(new Movimento(dia, new BigDecimal(outra).negate(), Tipo.DESPESA));
                    case 11 -> {
                        if (ChronoUnit.MONTHS.between(HOJE, dia) < mesesDeParcela) {
                            movimentos.add(new Movimento(dia, new BigDecimal(parcela).negate(), Tipo.FATURA));
                            existentes.put(YearMonth.from(dia), new BigDecimal(parcela));
                        }
                    }
                    default -> {}
                }
            }
        }

        static Cenario sorteado(Random sorteio) {
            Cenario c = new Cenario(
                    centavos(sorteio, 1_000_000),
                    centavos(sorteio, 300_000),
                    centavos(sorteio, 100_000),
                    centavos(sorteio, 80_000),
                    sorteio.nextInt(13));
            c.saldo = new BigDecimal(centavos(sorteio, 1_000_000));
            c.gasto = new GastoDoDiaADia(new BigDecimal(centavos(sorteio, 900_000)), 30 + sorteio.nextInt(61));
            c.limite = sorteio.nextInt(4) == 0 ? null : new BigDecimal(centavos(sorteio, 1_500_000));
            return c;
        }

        private static String centavos(Random sorteio, int maximo) {
            return BigDecimal.valueOf(1L + sorteio.nextInt(maximo), 2).toString();
        }

        void semGasto() {
            gasto = new GastoDoDiaADia(new BigDecimal("0.00"), 90);
        }

        RespostaDaCompra comprar(String valor) {
            return comprar(valor, valor);
        }

        RespostaDaCompra comprar(String valor, String aVista) {
            BigDecimal total = new BigDecimal(valor);
            int maximo = total.movePointRight(2)
                    .min(BigDecimal.valueOf(maximoDeParcelas))
                    .intValueExact();
            List<FormaNoCartao> formas = new ArrayList<>();
            for (int n = 1; n <= maximo; n++) {
                List<Parcela> parcelas = parcelas(total, n);
                List<Movimento> comACompra = new ArrayList<>(movimentos);
                parcelas.forEach(p ->
                        comACompra.add(new Movimento(p.vencimento(), p.valor().negate(), Tipo.FATURA)));
                formas.add(new FormaNoCartao(parcelas, comACompra));
            }
            return AvaliadorDeCompra.avaliar(new PedidoDeCompra(
                    HOJE,
                    total,
                    new BigDecimal(aVista),
                    saldo,
                    renda,
                    diasDeUso,
                    gasto,
                    movimentos,
                    receitaAtrasada,
                    formas,
                    existentes,
                    limite,
                    new BigDecimal("0.1365")));
        }

        private static List<Parcela> parcelas(BigDecimal total, int n) {
            long centavos = total.movePointRight(2).longValueExact();
            List<Parcela> parcelas = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                YearMonth fatura = YearMonth.of(2027, 2).plusMonths(i);
                long valor = centavos / n + (i == 0 ? centavos % n : 0);
                parcelas.add(new Parcela(fatura, fatura.atDay(11), BigDecimal.valueOf(valor, 2)));
            }
            return parcelas;
        }
    }
}
