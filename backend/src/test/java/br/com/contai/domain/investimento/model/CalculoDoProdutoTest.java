package br.com.contai.domain.investimento.model;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.domain.investimento.model.CalculoDoProduto.Evento;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CalculoDoProdutoTest {

    private final UUID ana = UUID.randomUUID();
    private final UUID cdb = UUID.randomUUID();
    private final List<Lancamento> lancamentos = new ArrayList<>();
    private final List<ValorInformado> valores = new ArrayList<>();

    /** Cada registro é criado um minuto depois do anterior, na ordem em que o teste escreve. */
    private Instant agora = Instant.parse("2026-12-01T12:00:00Z");

    private Lancamento lancar(TipoLancamento tipo, String valor, int dia) {
        agora = agora.plusSeconds(60);
        UUID transferenciaId = tipo == TipoLancamento.TRANSFERENCIA ? UUID.randomUUID() : null;
        Lancamento l = Lancamento.reconstituir(
                UUID.randomUUID(),
                ana,
                cdb,
                tipo,
                new BigDecimal(valor),
                dezembro(dia),
                null,
                transferenciaId,
                null,
                false,
                agora);
        lancamentos.add(l);
        return l;
    }

    private Lancamento saldoInicial(String valor, int dia) {
        return lancar(TipoLancamento.SALDO_INICIAL, valor, dia);
    }

    private Lancamento aplicar(String valor, int dia) {
        return lancar(TipoLancamento.TRANSFERENCIA, valor, dia);
    }

    private Lancamento resgatar(String valor, int dia) {
        return lancar(TipoLancamento.TRANSFERENCIA, "-" + valor, dia);
    }

    private ValorInformado informar(String valor, int dia) {
        agora = agora.plusSeconds(60);
        ValorInformado v = new ValorInformado(UUID.randomUUID(), ana, cdb, new BigDecimal(valor), dezembro(dia), agora);
        valores.add(v);
        return v;
    }

    private static LocalDate dezembro(int dia) {
        return LocalDate.of(2026, 12, dia);
    }

    private CalculoDoProduto calculo() {
        return new CalculoDoProduto(lancamentos, valores);
    }

    private void confere(String aplicado, String resgatado, String valorAtual, String rendimento) {
        NumerosDoInvestimento n = calculo().numeros();
        assertThat(n.aplicado()).as("aplicado").isEqualByComparingTo(aplicado);
        assertThat(n.resgatado()).as("resgatado").isEqualByComparingTo(resgatado);
        assertThat(n.valorAtual()).as("valor atual").isEqualByComparingTo(valorAtual);
        if (rendimento == null) {
            assertThat(n.rendimento()).as("rendimento").isNull();
        } else {
            assertThat(n.rendimento()).as("rendimento").isEqualByComparingTo(rendimento);
        }
    }

    // ---------- os exemplos da issue #290 ----------

    @Test
    void aplicaAtualizaAplicaDeNovoEResgata() {
        saldoInicial("0.00", 1);
        aplicar("6000.00", 1);
        confere("6000", "0", "6000", null);

        informar("6300.00", 10);
        confere("6000", "0", "6300", "300");

        aplicar("500.00", 11);
        confere("6500", "0", "6800", "300");

        resgatar("800.00", 12);
        confere("6500", "800", "6000", "300");
    }

    @Test
    void rendimentoPodeSerNegativo() {
        saldoInicial("1000.00", 1);
        informar("946.50", 10);

        confere("1000", "0", "946.50", "-53.50");
        assertThat(calculo().numeros().rendimentoPercentual()).isEqualTo("-5.4"); // -5,35: meio para longe do zero
    }

    /** O valor e a transferência são gravados no mesmo instante. */
    @Test
    void resgateTotalZeraOProdutoEOQueVeioAMaisERendimento() {
        saldoInicial("1000.00", 1);
        ValorInformado valor = informar("1050.00", 10);
        agora = valor.informadoEm().minusSeconds(60);
        Lancamento resgate = resgatar("1050.00", 10);
        assertThat(resgate.getCriadoEm()).isEqualTo(valor.informadoEm());

        confere("1000", "1050", "0", "50");
        assertThat(calculo().historico()).containsExactly(new Evento(resgate, null), new Evento(null, valor));
    }

    // ---------- ordem ----------

    @Test
    void noMesmoDiaValeAOrdemEmQueFoiRegistrado() {
        saldoInicial("0.00", 1);
        aplicar("1000.00", 10);
        informar("1010.00", 10);
        confere("1000", "0", "1010", "10");

        aplicar("200.00", 10);
        confere("1200", "0", "1210", "10");
    }

    @Test
    void movimentacaoAntigaRegistradaDepoisMudaOAplicadoENaoOValorAtual() {
        saldoInicial("1000.00", 1);
        informar("1200.00", 10);
        aplicar("150.00", 9);

        confere("1150", "0", "1200", "50");
    }

    @Test
    void valeOValorDeMaiorDataENaoOUltimoRegistrado() {
        saldoInicial("1000.00", 1);
        informar("1100.00", 10);
        informar("1050.00", 5);

        confere("1000", "0", "1100", "100");
        assertThat(calculo().atualizadoEm()).isEqualTo(dezembro(10));
    }

    /** "Corrigir saldo de hoje" move a data do saldo inicial para hoje, depois do valor já informado. */
    @Test
    void saldoInicialNuncaContaComoMovimentoDepoisDoValor() {
        informar("1100.00", 5);
        saldoInicial("1000.00", 10);

        confere("1000", "0", "1100", "100");
    }

    // ---------- dados de antes da ADR 0030 ----------

    @Test
    void receitaEDespesaAntigasMudamOValorAtualENaoOAplicado() {
        saldoInicial("1000.00", 1);
        lancar(TipoLancamento.RECEITA, "80.00", 5);
        lancar(TipoLancamento.DESPESA, "-30.00", 6);
        confere("1000", "0", "1050", null);

        informar("1060.00", 10);
        lancar(TipoLancamento.RECEITA, "5.00", 11);
        confere("1000", "0", "1065", "65");
    }

    /** Visto de cada lado: a entrada é aplicação num produto, e a saída é resgate no outro. */
    @Test
    void transferenciaAntigaEntreProdutosContaPeloSinal() {
        saldoInicial("1000.00", 1);
        resgatar("400.00", 5);
        confere("1000", "400", "600", null);

        aplicar("100.00", 6);
        confere("1100", "400", "700", null);
    }

    // ---------- variação ----------

    @Test
    void variacaoComparaComOQueOProdutoValiaLogoAntes() {
        saldoInicial("5000.00", 1);
        aplicar("500.00", 2);
        ValorInformado primeiro = informar("5600.00", 10);
        aplicar("1000.00", 10);
        resgatar("200.00", 12);
        ValorInformado segundo = informar("6463.35", 20);
        aplicar("999.00", 21);

        assertThat(calculo().variacao(primeiro)).isEqualByComparingTo("100.00");
        assertThat(calculo().variacao(segundo)).isEqualByComparingTo("63.35");
    }

    // ---------- histórico ----------

    @Test
    void historicoVemDoMaisNovoParaOMaisAntigoSemOSaldoInicial() {
        saldoInicial("0.00", 1);
        Lancamento antes = aplicar("100.00", 10);
        ValorInformado valor = informar("101.00", 10);
        Lancamento depois = resgatar("50.00", 10);
        Lancamento atrasada = aplicar("30.00", 3);

        assertThat(calculo().historico())
                .containsExactly(
                        new Evento(depois, null),
                        new Evento(null, valor),
                        new Evento(antes, null),
                        new Evento(atrasada, null));
    }
}
