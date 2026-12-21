package br.com.contai.domain.recorrencia.model;

import static br.com.contai.domain.recorrencia.model.SituacaoPrevisto.ATRASADO;
import static br.com.contai.domain.recorrencia.model.SituacaoPrevisto.A_CONFIRMAR;
import static br.com.contai.domain.recorrencia.model.SituacaoPrevisto.CONFIRMADO;
import static br.com.contai.domain.recorrencia.model.SituacaoPrevisto.PREVISTO;
import static br.com.contai.domain.recorrencia.model.SituacaoPrevisto.PULADO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Com hoje em 03/02/2027 e tudo pendente desde janeiro, como na tabela da issue #153:
 *
 * <pre>
 * Recorrência                     Ref. janeiro      Ref. fevereiro    Ref. março
 * Salário, receita, 5º dia útil   07/01, atrasado   05/02, previsto   05/03, previsto
 * Aluguel, despesa, dia 31        01/02, atrasado   01/03, previsto   31/03, previsto
 * </pre>
 */
class CalculadoraDePrevistosTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 2, 3);
    private static final YearMonth DEZEMBRO_2026 = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);
    private static final YearMonth ABRIL = YearMonth.of(2027, 4);

    private final UUID ana = UUID.randomUUID();
    private final UUID nubank = UUID.randomUUID();
    private final Recorrencia salario = recorrencia(
            "Salário",
            TipoMovimento.RECEITA,
            "4000.00",
            RegraDeData.diaUtil(5),
            Frequencia.MENSAL,
            null,
            JANEIRO,
            null);
    private final Recorrencia aluguel = recorrencia(
            "Aluguel",
            TipoMovimento.DESPESA,
            "-1500.00",
            RegraDeData.diaFixo(31),
            Frequencia.MENSAL,
            null,
            JANEIRO,
            null);

    private final List<Ocorrencia> ocorrencias = new ArrayList<>();
    private final List<Lancamento> lancamentos = new ArrayList<>();

    // ---------- a tabela da issue ----------

    @Test
    void atrasadosDeJaneiroVemDoMaisAntigoParaOMaisNovo() {
        Previstos previstos = calcular(FEVEREIRO, salario, aluguel);

        assertThat(previstos.atrasados())
                .extracting(Previsto::nome, Previsto::mesReferencia, Previsto::data, Previsto::situacao)
                .containsExactly(
                        tuple("Salário", JANEIRO, LocalDate.of(2027, 1, 7), ATRASADO),
                        tuple("Aluguel", JANEIRO, LocalDate.of(2027, 2, 1), ATRASADO));
    }

    @Test
    void fevereiroTemSoOSalarioDeFevereiroPorqueOAluguelDeJaneiroEstaAtrasado() {
        Previstos previstos = calcular(FEVEREIRO, salario, aluguel);

        assertThat(previstos.doMes())
                .extracting(Previsto::nome, Previsto::mesReferencia, Previsto::data, Previsto::situacao)
                .containsExactly(tuple("Salário", FEVEREIRO, LocalDate.of(2027, 2, 5), PREVISTO));
    }

    @Test
    void marcoTemDoisAlugueis() {
        Previstos previstos = calcular(MARCO, salario, aluguel);

        assertThat(previstos.doMes())
                .extracting(Previsto::nome, Previsto::mesReferencia, Previsto::data, Previsto::situacao)
                .containsExactly(
                        tuple("Aluguel", FEVEREIRO, LocalDate.of(2027, 3, 1), PREVISTO),
                        tuple("Salário", MARCO, LocalDate.of(2027, 3, 5), PREVISTO),
                        tuple("Aluguel", MARCO, LocalDate.of(2027, 3, 31), PREVISTO));
    }

    @Test
    void janeiroNaoRepeteOsAtrasados() {
        assertThat(calcular(JANEIRO, salario, aluguel).doMes()).isEmpty();
    }

    @Test
    void atrasadosSaoIguaisParaQualquerMesPedido() {
        List<Previsto> deFevereiro = calcular(FEVEREIRO, salario, aluguel).atrasados();

        assertThat(calcular(YearMonth.of(2027, 6), salario, aluguel).atrasados())
                .isEqualTo(deFevereiro);
        assertThat(calcular(YearMonth.of(2026, 6), salario, aluguel).atrasados())
                .isEqualTo(deFevereiro);
    }

    @Test
    void atrasadoContinuaAtrasadoDepoisDeVirarOMes() {
        Previstos emAbril = CalculadoraDePrevistos.calcular(
                List.of(salario), ocorrencias, lancamentos, List.of(), ABRIL, LocalDate.of(2027, 4, 20));

        assertThat(emAbril.atrasados())
                .extracting(Previsto::mesReferencia)
                .containsExactly(JANEIRO, FEVEREIRO, MARCO, ABRIL);
    }

    @Test
    void pendenteUsaValorContaECategoriaDaRecorrencia() {
        Previsto doSalario = calcular(FEVEREIRO, salario).doMes().getFirst();

        assertThat(doSalario.recorrenciaId()).isEqualTo(salario.getId());
        assertThat(doSalario.tipo()).isEqualTo(TipoMovimento.RECEITA);
        assertThat(doSalario.valor()).isEqualByComparingTo("4000.00");
        assertThat(doSalario.contaId()).isEqualTo(nubank);
        assertThat(doSalario.categoriaId()).isNull();
        assertThat(doSalario.dataAjustada()).isFalse();
        assertThat(doSalario.lancamentoId()).isNull();
    }

    // ---------- data fora do mês de referência ----------

    @Test
    void receitaNoDia1DeJaneiroCaiEm31DeDezembroEApareceEmDezembro() {
        Recorrencia rendimento = recorrencia(
                "Rendimento",
                TipoMovimento.RECEITA,
                "50.00",
                RegraDeData.diaFixo(1),
                Frequencia.MENSAL,
                null,
                JANEIRO,
                null);
        LocalDate hoje = LocalDate.of(2026, 12, 18);

        Previstos dezembro = CalculadoraDePrevistos.calcular(
                List.of(rendimento), ocorrencias, lancamentos, List.of(), DEZEMBRO_2026, hoje);

        assertThat(dezembro.doMes())
                .extracting(Previsto::mesReferencia, Previsto::data, Previsto::situacao)
                .containsExactly(tuple(JANEIRO, LocalDate.of(2026, 12, 31), PREVISTO));
        // Janeiro fica sem: o de janeiro caiu em dezembro, e o de fevereiro cai em 01/02
        assertThat(CalculadoraDePrevistos.calcular(
                                List.of(rendimento), ocorrencias, lancamentos, List.of(), JANEIRO, hoje)
                        .doMes())
                .isEmpty();
    }

    // ---------- frequência, início e fim ----------

    @Test
    void anualSoNoMesDela() {
        // 20/03/2027 é sábado: a despesa passa para segunda, 22/03
        Recorrencia ipva = recorrencia(
                "IPVA", TipoMovimento.DESPESA, "-1800.00", RegraDeData.diaFixo(20), Frequencia.ANUAL, 3, JANEIRO, null);

        assertThat(calcular(FEVEREIRO, ipva).doMes()).isEmpty();
        assertThat(calcular(ABRIL, ipva).doMes()).isEmpty();
        assertThat(calcular(MARCO, ipva).doMes())
                .extracting(Previsto::mesReferencia, Previsto::data)
                .containsExactly(tuple(MARCO, LocalDate.of(2027, 3, 22)));
        assertThat(calcular(YearMonth.of(2028, 3), ipva).doMes()).hasSize(1);
        assertThat(calcular(FEVEREIRO, ipva).atrasados()).isEmpty();
    }

    @Test
    void nadaAntesDoInicio() {
        Recorrencia desdeMarco = recorrencia(
                "Academia",
                TipoMovimento.DESPESA,
                "-99.90",
                RegraDeData.diaFixo(10),
                Frequencia.MENSAL,
                null,
                MARCO,
                null);

        assertThat(calcular(FEVEREIRO, desdeMarco).doMes()).isEmpty();
        assertThat(calcular(FEVEREIRO, desdeMarco).atrasados()).isEmpty();
        assertThat(calcular(MARCO, desdeMarco).doMes()).hasSize(1);
    }

    @Test
    void nadaDepoisDoFimMasOAtrasadoDaEncerradaContinua() {
        Recorrencia encerrada = recorrencia(
                "Curso",
                TipoMovimento.DESPESA,
                "-300.00",
                RegraDeData.diaFixo(10),
                Frequencia.MENSAL,
                null,
                JANEIRO,
                JANEIRO);

        Previstos previstos = calcular(FEVEREIRO, encerrada);

        assertThat(previstos.doMes()).isEmpty();
        assertThat(calcular(MARCO, encerrada).doMes()).isEmpty();
        assertThat(previstos.atrasados()).extracting(Previsto::mesReferencia).containsExactly(JANEIRO);
    }

    // ---------- situação ----------

    @Test
    void dataIgualAHojeEAConfirmar() {
        Previstos previstos = CalculadoraDePrevistos.calcular(
                List.of(salario), ocorrencias, lancamentos, List.of(), FEVEREIRO, LocalDate.of(2027, 2, 5));

        assertThat(previstos.doMes()).extracting(Previsto::situacao).containsExactly(A_CONFIRMAR);
    }

    @Test
    void puladoSaiDosAtrasadosEApareceNoMesDaData() {
        Ocorrencia pulada = ocorrencia(salario, JANEIRO);
        pulada.pular();
        ocorrencias.add(pulada);

        assertThat(calcular(FEVEREIRO, salario).atrasados()).isEmpty();
        assertThat(calcular(JANEIRO, salario).doMes())
                .extracting(Previsto::data, Previsto::situacao)
                .containsExactly(tuple(LocalDate.of(2027, 1, 7), PULADO));
    }

    @Test
    void desfazerOPuloVoltaParaAtrasado() {
        Ocorrencia ocorrencia = ocorrencia(salario, JANEIRO);
        ocorrencia.pular();
        ocorrencia.desfazerPulo();
        ocorrencias.add(ocorrencia);

        assertThat(calcular(FEVEREIRO, salario).atrasados())
                .extracting(Previsto::situacao)
                .containsExactly(ATRASADO);
    }

    @Test
    void linhaSemLancamentoSemPuloESemAjusteEPendente() {
        // É o que sobra quando o lançamento confirmado é excluído: o banco anula só o lancamento_id
        ocorrencias.add(ocorrencia(salario, JANEIRO));

        assertThat(calcular(FEVEREIRO, salario).atrasados())
                .extracting(Previsto::mesReferencia, Previsto::situacao)
                .containsExactly(tuple(JANEIRO, ATRASADO));
    }

    // ---------- data ajustada ----------

    @Test
    void ajusteVaiParaOutroMesEMudaOMesEmQueAparece() {
        Ocorrencia ajustada = ocorrencia(salario, FEVEREIRO);
        ajustada.ajustarData(LocalDate.of(2027, 3, 2));
        ocorrencias.add(ajustada);

        assertThat(calcular(FEVEREIRO, salario).doMes()).isEmpty();
        assertThat(calcular(MARCO, salario).doMes())
                .extracting(Previsto::mesReferencia, Previsto::data, Previsto::dataAjustada)
                .containsExactly(
                        tuple(FEVEREIRO, LocalDate.of(2027, 3, 2), true),
                        tuple(MARCO, LocalDate.of(2027, 3, 5), false));
    }

    @Test
    void ajusteParaOPassadoViraAtrasado() {
        Ocorrencia ajustada = ocorrencia(aluguel, FEVEREIRO);
        ajustada.ajustarData(LocalDate.of(2027, 2, 1));
        ocorrencias.add(ajustada);

        assertThat(calcular(FEVEREIRO, aluguel).atrasados())
                .extracting(Previsto::mesReferencia, Previsto::data, Previsto::dataAjustada)
                .containsExactly(
                        tuple(JANEIRO, LocalDate.of(2027, 2, 1), false),
                        tuple(FEVEREIRO, LocalDate.of(2027, 2, 1), true));
    }

    @Test
    void voltarParaARegraUsaADataCalculada() {
        Ocorrencia ocorrencia = ocorrencia(salario, FEVEREIRO);
        ocorrencia.ajustarData(LocalDate.of(2027, 2, 10));
        ocorrencia.ajustarData(null);
        ocorrencias.add(ocorrencia);

        assertThat(calcular(FEVEREIRO, salario).doMes())
                .extracting(Previsto::data, Previsto::dataAjustada)
                .containsExactly(tuple(LocalDate.of(2027, 2, 5), false));
    }

    // ---------- editar a recorrência ----------

    @Test
    void mudarOValorMudaOsPendentesInclusiveOAtrasado() {
        salario.editar("Salário", new BigDecimal("4500.00"), conta(), null, null, RegraDeData.diaUtil(5), FEVEREIRO);

        Previstos previstos = calcular(FEVEREIRO, salario);

        assertThat(previstos.atrasados())
                .extracting(p -> p.valor().toPlainString())
                .containsExactly("4500.00");
        assertThat(previstos.doMes()).extracting(p -> p.valor().toPlainString()).containsExactly("4500.00");
    }

    @Test
    void editarARegraNaoApagaADataAjustada() {
        Ocorrencia ajustada = ocorrencia(salario, FEVEREIRO);
        ajustada.ajustarData(LocalDate.of(2027, 2, 12));
        ocorrencias.add(ajustada);

        salario.editar("Salário", new BigDecimal("4000.00"), conta(), null, null, RegraDeData.ultimoDia(), FEVEREIRO);

        assertThat(calcular(FEVEREIRO, salario).doMes())
                .extracting(Previsto::data, Previsto::dataAjustada)
                .containsExactly(tuple(LocalDate.of(2027, 2, 12), true));
    }

    // ---------- confirmado ----------

    @Test
    void confirmadoContaNoMesDoLancamentoComOsDadosDoLancamento() {
        // Janeiro confirmado com atraso, em abril, em outra conta e com outro valor
        UUID inter = UUID.randomUUID();
        UUID categoria = UUID.randomUUID();
        Lancamento recebido = lancamento(inter, "4100.00", LocalDate.of(2027, 4, 9), categoria);
        ocorrencias.add(confirmada(salario, JANEIRO, recebido));

        assertThat(calcular(FEVEREIRO, salario).atrasados()).isEmpty();
        assertThat(calcular(JANEIRO, salario).doMes()).isEmpty();

        lancamentos.add(recebido);
        // Abril tem também o salário de abril, pendente, em 06/04
        Previsto confirmado = calcular(ABRIL, salario).doMes().stream()
                .filter(p -> p.situacao() == CONFIRMADO)
                .findFirst()
                .orElseThrow();
        assertThat(confirmado.situacao()).isEqualTo(CONFIRMADO);
        assertThat(confirmado.mesReferencia()).isEqualTo(JANEIRO);
        assertThat(confirmado.nome()).isEqualTo("Salário");
        assertThat(confirmado.data()).isEqualTo(LocalDate.of(2027, 4, 9));
        assertThat(confirmado.valor()).isEqualByComparingTo("4100.00");
        assertThat(confirmado.contaId()).isEqualTo(inter);
        assertThat(confirmado.categoriaId()).isEqualTo(categoria);
        assertThat(confirmado.lancamentoId()).isEqualTo(recebido.getId());
    }

    // ---------- data prevista e dia movido pela regra (issue #209, item 11) ----------

    @Test
    void confirmadoGuardaODiaEmQueEraEsperado() {
        Lancamento recebido = lancamento(nubank, "4000.00", LocalDate.of(2027, 2, 21), null);
        ocorrencias.add(confirmada(salario, FEVEREIRO, recebido));
        lancamentos.add(recebido);

        Previsto confirmado = calcular(FEVEREIRO, salario).doMes().getFirst();

        assertThat(confirmado.data()).isEqualTo(LocalDate.of(2027, 2, 21));
        assertThat(confirmado.dataPrevista()).isEqualTo(LocalDate.of(2027, 2, 5));
        assertThat(confirmado.dataDaRegra()).isNull();
    }

    @Test
    void pendenteMovidoDoDomingoTrazODiaDaRegra() {
        // 31/01/2027 é domingo: o aluguel de janeiro passa para 01/02
        Previsto deJaneiro = calcular(FEVEREIRO, aluguel).atrasados().getFirst();

        assertThat(deJaneiro.data()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(deJaneiro.dataPrevista()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(deJaneiro.dataDaRegra()).isEqualTo(LocalDate.of(2027, 1, 31));
    }

    @Test
    void pendenteQueNaoFoiMovidoNaoTrazODiaDaRegra() {
        assertThat(calcular(MARCO, salario, aluguel).doMes())
                .extracting(Previsto::nome, Previsto::data, Previsto::dataDaRegra)
                .contains(
                        tuple("Salário", LocalDate.of(2027, 3, 5), null),
                        tuple("Aluguel", LocalDate.of(2027, 3, 31), null));
    }

    @Test
    void confirmadoMovidoDoDomingoTrazODiaDaRegra() {
        Lancamento pago = lancamento(nubank, "-1500.00", LocalDate.of(2027, 2, 3), null);
        ocorrencias.add(confirmada(aluguel, JANEIRO, pago));
        lancamentos.add(pago);

        Previsto confirmado = calcular(FEVEREIRO, aluguel).doMes().stream()
                .filter(p -> p.situacao() == CONFIRMADO)
                .findFirst()
                .orElseThrow();

        assertThat(confirmado.dataPrevista()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(confirmado.dataDaRegra()).isEqualTo(LocalDate.of(2027, 1, 31));
    }

    @Test
    void dataAjustadaAMaoNaoTrazODiaDaRegra() {
        Ocorrencia ajustada = ocorrencia(aluguel, JANEIRO);
        ajustada.ajustarData(LocalDate.of(2027, 2, 2));
        ocorrencias.add(ajustada);

        Previsto deJaneiro = calcular(FEVEREIRO, aluguel).atrasados().getFirst();

        assertThat(deJaneiro.dataPrevista()).isEqualTo(LocalDate.of(2027, 2, 2));
        assertThat(deJaneiro.dataDaRegra()).isNull();
    }

    @Test
    void noCartaoODiaNaoEMovidoEntaoNaoTrazODiaDaRegra() {
        Recorrencia streaming = Recorrencia.reconstituir(
                UUID.randomUUID(),
                ana,
                null,
                UUID.randomUUID(),
                null,
                "Streaming",
                TipoMovimento.DESPESA,
                new BigDecimal("-40.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(31),
                JANEIRO,
                null,
                Instant.parse("2026-12-10T12:00:00Z"));

        Previsto deJaneiro = calcular(FEVEREIRO, streaming).atrasados().getFirst();

        assertThat(deJaneiro.data()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(deJaneiro.dataDaRegra()).isNull();
    }

    @Test
    void confirmadoNaoSeRepeteComoPendenteNoMesDaRegra() {
        Lancamento recebido = lancamento(nubank, "4000.00", LocalDate.of(2027, 2, 5), null);
        ocorrencias.add(confirmada(salario, FEVEREIRO, recebido));
        lancamentos.add(recebido);

        assertThat(calcular(FEVEREIRO, salario).doMes())
                .extracting(Previsto::mesReferencia, Previsto::situacao)
                .containsExactly(tuple(FEVEREIRO, CONFIRMADO));
    }

    @Test
    void lancamentoQueNaoVeioDeRecorrenciaNaoAparece() {
        lancamentos.add(lancamento(nubank, "10.00", LocalDate.of(2027, 2, 10), null));

        assertThat(calcular(FEVEREIRO, salario).doMes())
                .extracting(Previsto::situacao)
                .containsExactly(PREVISTO);
    }

    // ---------- pendentes até uma data ----------

    @Test
    void pendentesAteODiaTrazemOsAtrasadosEOQueCaiAteEle() {
        List<Previsto> pendentes = pendentesAte(LocalDate.of(2027, 2, 28), salario, aluguel);

        assertThat(pendentes)
                .extracting(Previsto::nome, Previsto::mesReferencia, Previsto::situacao)
                .containsExactly(
                        tuple("Salário", JANEIRO, ATRASADO),
                        tuple("Aluguel", JANEIRO, ATRASADO),
                        tuple("Salário", FEVEREIRO, PREVISTO));
    }

    @Test
    void pendentesDeUmLimiteMaisLongeNaoRepetemOsAtrasados() {
        List<Previsto> pendentes = pendentesAte(LocalDate.of(2027, 3, 31), salario, aluguel);

        assertThat(pendentes)
                .extracting(Previsto::nome, Previsto::mesReferencia)
                .containsExactly(
                        tuple("Salário", JANEIRO),
                        tuple("Aluguel", JANEIRO),
                        tuple("Salário", FEVEREIRO),
                        tuple("Aluguel", FEVEREIRO),
                        tuple("Salário", MARCO),
                        tuple("Aluguel", MARCO));
    }

    @Test
    void pendenteDoMesSeguinteQueCaiAntesDoLimiteEntra() {
        ocorrencias.add(Ocorrencia.reconstituir(
                UUID.randomUUID(),
                ana,
                salario.getId(),
                MARCO,
                null,
                null,
                false,
                LocalDate.of(2027, 2, 26),
                Instant.now()));

        List<Previsto> pendentes = pendentesAte(LocalDate.of(2027, 2, 28), salario);

        assertThat(pendentes)
                .extracting(Previsto::mesReferencia, Previsto::data)
                .containsExactly(
                        tuple(JANEIRO, LocalDate.of(2027, 1, 7)),
                        tuple(FEVEREIRO, LocalDate.of(2027, 2, 5)),
                        tuple(MARCO, LocalDate.of(2027, 2, 26)));
    }

    @Test
    void pendentesSemOPuladoSemOConfirmadoEAteOFim() {
        ocorrencias.add(Ocorrencia.reconstituir(
                UUID.randomUUID(), ana, salario.getId(), JANEIRO, null, null, true, null, Instant.now()));
        Lancamento recebido = lancamento(nubank, "4000.00", LocalDate.of(2027, 2, 3), null);
        ocorrencias.add(confirmada(salario, FEVEREIRO, recebido));
        Recorrencia encerrada = recorrencia(
                "Academia",
                TipoMovimento.DESPESA,
                "-100.00",
                RegraDeData.diaFixo(10),
                Frequencia.MENSAL,
                null,
                JANEIRO,
                JANEIRO);

        List<Previsto> pendentes = pendentesAte(LocalDate.of(2027, 3, 31), salario, encerrada);

        assertThat(pendentes)
                .extracting(Previsto::nome, Previsto::mesReferencia)
                .containsExactly(tuple("Academia", JANEIRO), tuple("Salário", MARCO));
    }

    // ---------- auxiliares ----------

    private List<Previsto> pendentesAte(LocalDate limite, Recorrencia... recorrencias) {
        return CalculadoraDePrevistos.pendentesAte(List.of(recorrencias), ocorrencias, limite, HOJE);
    }

    private Previstos calcular(YearMonth mes, Recorrencia... recorrencias) {
        return CalculadoraDePrevistos.calcular(List.of(recorrencias), ocorrencias, lancamentos, List.of(), mes, HOJE);
    }

    private Recorrencia recorrencia(
            String nome,
            TipoMovimento tipo,
            String valor,
            RegraDeData regra,
            Frequencia frequencia,
            Integer mesDoAno,
            YearMonth inicio,
            YearMonth fim) {
        return Recorrencia.reconstituir(
                UUID.randomUUID(),
                ana,
                nubank,
                null,
                null,
                nome,
                tipo,
                new BigDecimal(valor),
                frequencia,
                mesDoAno,
                regra,
                inicio,
                fim,
                Instant.parse("2026-12-10T12:00:00Z"));
    }

    private Ocorrencia ocorrencia(Recorrencia recorrencia, YearMonth mesReferencia) {
        return Ocorrencia.reconstituir(
                UUID.randomUUID(), ana, recorrencia.getId(), mesReferencia, null, null, false, null, Instant.now());
    }

    private Ocorrencia confirmada(Recorrencia recorrencia, YearMonth mesReferencia, Lancamento lancamento) {
        return Ocorrencia.reconstituir(
                UUID.randomUUID(),
                ana,
                recorrencia.getId(),
                mesReferencia,
                lancamento.getId(),
                null,
                false,
                null,
                Instant.now());
    }

    private Lancamento lancamento(UUID contaId, String valor, LocalDate data, UUID categoriaId) {
        return Lancamento.reconstituir(
                UUID.randomUUID(),
                ana,
                contaId,
                TipoLancamento.RECEITA,
                new BigDecimal(valor),
                data,
                null,
                null,
                categoriaId,
                false,
                Instant.now());
    }

    private Conta conta() {
        return Conta.reconstituir(
                nubank,
                ana,
                "Nubank",
                TipoConta.CORRENTE,
                null,
                null,
                new BigDecimal("0.00"),
                LocalDate.of(2026, 12, 10),
                false,
                Instant.now());
    }
}
