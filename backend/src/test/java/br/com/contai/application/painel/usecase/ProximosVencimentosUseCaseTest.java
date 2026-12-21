package br.com.contai.application.painel.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.painel.dto.VencimentoDto;
import br.com.contai.application.recorrencia.usecase.AjustarDataPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoUseCase;
import br.com.contai.application.recorrencia.usecase.PularPrevistoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.painel.model.Vencimento;
import br.com.contai.domain.painel.model.Vencimento.Acao;
import br.com.contai.domain.painel.model.Vencimento.Tipo;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Hoje é 14/12/2026, então o 30º dia é 13/01/2027. O cartão Nubank fecha 10 e vence 17: a fatura de 11/2026 venceu em
 * 17/11, a de 12/2026 fechou em 10/12 e vence em 17/12, e a aberta, de 01/2027, vence em 17/01, depois do limite.
 */
class ProximosVencimentosUseCaseTest {

    private static final YearMonth OUTUBRO = YearMonth.of(2026, 10);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = MES_ATUAL;
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Conta corrente", "3000.00", LocalDate.of(2026, 10, 1));

    private final ProximosVencimentosUseCase vencimentos = new ProximosVencimentosUseCase(
            new CompromissosPendentes(
                    cenario.recorrencias,
                    cenario.ocorrencias,
                    cenario.cartoes,
                    cenario.compras,
                    cenario.faturas,
                    cenario.usuarioLogado),
            cenario.contas,
            cenario.cartoes,
            cenario.categorias,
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
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);
    private final AjustarDataPrevistoUseCase ajustar =
            new AjustarDataPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);

    // ---------- ordem e período ----------

    @Test
    void atrasadosPrimeiroDepoisDeHojeAteOTrigesimoDia() {
        uma("Trigésimo dia", "-10.00", 13, JANEIRO);
        uma("Amanhã", "-10.00", 15, DEZEMBRO);
        uma("Fora", "-10.00", 14, JANEIRO);
        uma("Atrasado novo", "-10.00", 10, DEZEMBRO);
        uma("Hoje", "-10.00", 14, DEZEMBRO);
        uma("Atrasado antigo", "-10.00", 5, NOVEMBRO);

        assertThat(listar())
                .extracting(Vencimento::nome, Vencimento::data, Vencimento::atrasado)
                .containsExactly(
                        tuple("Atrasado antigo", LocalDate.of(2026, 11, 5), true),
                        tuple("Atrasado novo", LocalDate.of(2026, 12, 10), true),
                        tuple("Hoje", HOJE, false),
                        tuple("Amanhã", LocalDate.of(2026, 12, 15), false),
                        tuple("Trigésimo dia", LocalDate.of(2027, 1, 13), false));
    }

    @Test
    void emDezembroTrazJaneiroAtravessandoOAno() {
        UUID aluguel = mensal("Aluguel", "-800.00", 5, DEZEMBRO, conta);
        confirmar.executar(aluguel, DEZEMBRO, new BigDecimal("-800.00"), LocalDate.of(2026, 12, 7), conta, false);

        // 05/01/2027 é terça; a de dezembro já foi confirmada, e a de fevereiro passa do limite
        assertThat(listar())
                .extracting(Vencimento::nome, Vencimento::data, Vencimento::mesReferencia)
                .containsExactly(tuple("Aluguel", LocalDate.of(2027, 1, 5), JANEIRO));
    }

    @Test
    void atrasadoMuitoAntigoEAnualEntramSemLimiteDeTempo() {
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                conta,
                null,
                null,
                "IPVA",
                TipoMovimento.DESPESA,
                new BigDecimal("-1200.00"),
                Frequencia.ANUAL,
                3,
                RegraDeData.diaFixo(16),
                YearMonth.of(2025, 3),
                null,
                CenarioContas.AGORA));

        // 16/03/2025 é domingo e passa para segunda, e a linha diz o dia da regra; a de 2027 ainda não chegou
        assertThat(listar())
                .extracting(Vencimento::nome, Vencimento::data, Vencimento::atrasado, Vencimento::dataDaRegra)
                .containsExactly(
                        tuple("IPVA", LocalDate.of(2025, 3, 17), true, LocalDate.of(2025, 3, 16)),
                        tuple("IPVA", LocalDate.of(2026, 3, 16), true, null));
    }

    // ---------- recorrências ----------

    @Test
    void recorrenciaDeReceitaDespesaEPulada() {
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        UUID moradia = cenario.categoria("Moradia", TipoCategoria.DESPESA);
        UUID freela = uma("Freela", "500.00", 18, DEZEMBRO);
        cenario.recorrencias.salvar(recorrencia("Salário", "4000.00", conta, null, salario, 4, JANEIRO, JANEIRO));
        Recorrencia aluguel = recorrencia("Aluguel", "-800.00", conta, null, moradia, 21, DEZEMBRO, DEZEMBRO);
        cenario.recorrencias.salvar(aluguel);
        UUID academia = uma("Academia", "-100.00", 22, DEZEMBRO);
        pular.executar(academia, DEZEMBRO);

        List<VencimentoDto> lista = vencimentos.executar();

        assertThat(lista)
                .extracting(
                        d -> d.vencimento().nome(),
                        d -> d.vencimento().movimento(),
                        d -> d.vencimento().valor())
                .containsExactly(
                        tuple("Freela", TipoMovimento.RECEITA, new BigDecimal("500.00")),
                        tuple("Aluguel", TipoMovimento.DESPESA, new BigDecimal("-800.00")),
                        tuple("Salário", TipoMovimento.RECEITA, new BigDecimal("4000.00")));
        VencimentoDto doAluguel = lista.get(1);
        Vencimento v = doAluguel.vencimento();
        assertThat(v.tipo()).isEqualTo(Tipo.RECORRENCIA);
        assertThat(v.acao()).isEqualTo(Acao.CONFIRMAR);
        assertThat(v.recorrenciaId()).isEqualTo(aluguel.getId());
        assertThat(v.mesReferencia()).isEqualTo(DEZEMBRO);
        assertThat(doAluguel.conta().id()).isEqualTo(conta);
        assertThat(doAluguel.conta().nome()).isEqualTo("Conta corrente");
        assertThat(doAluguel.conta().arquivada()).isFalse();
        assertThat(doAluguel.cartao()).isNull();
        assertThat(doAluguel.categoria().nome()).isEqualTo("Moradia");
        assertThat(lista.get(0).categoria()).isNull();
        assertThat(lista.get(0).vencimento().recorrenciaId()).isEqualTo(freela);
    }

    @Test
    void dataAjustadaVaiParaONovoDiaComOMesDeReferenciaDaOcorrencia() {
        UUID internet = uma("Internet", "-100.00", 5, JANEIRO);
        UUID luz = uma("Luz", "-100.00", 28, DEZEMBRO);

        ajustar.executar(internet, JANEIRO, LocalDate.of(2026, 12, 16));
        // Para depois do limite, sai da lista
        ajustar.executar(luz, DEZEMBRO, LocalDate.of(2027, 1, 20));

        assertThat(listar())
                .extracting(Vencimento::nome, Vencimento::data, Vencimento::mesReferencia)
                .containsExactly(tuple("Internet", LocalDate.of(2026, 12, 16), JANEIRO));
    }

    // ---------- faturas ----------

    @Test
    void faturaAtrasadaFechadaAbertaPagaEComCredito() {
        UUID nubank = cartao("Nubank", 10, 17, OUTUBRO);
        compra(nubank, "-100.00", LocalDate.of(2026, 9, 20), OUTUBRO);
        cenario.pagarFatura(nubank, OUTUBRO);
        compra(nubank, "-200.00", LocalDate.of(2026, 10, 20), NOVEMBRO);
        compra(nubank, "-300.00", LocalDate.of(2026, 11, 20), DEZEMBRO);
        // Fecha 21 e vence 28: a de dezembro ainda está aberta e vence dentro dos 30 dias
        UUID inter = cartao("Inter", 21, 28, DEZEMBRO);
        compra(inter, "-50.00", HOJE, DEZEMBRO);
        UUID c6 = cartao("C6", 21, 28, DEZEMBRO);
        compra(c6, "-50.00", HOJE, DEZEMBRO);
        compra(c6, "80.00", HOJE, DEZEMBRO);

        List<VencimentoDto> lista = vencimentos.executar();

        assertThat(lista)
                .extracting(
                        d -> d.vencimento().nome(),
                        d -> d.vencimento().data(),
                        d -> d.vencimento().atrasado(),
                        d -> d.vencimento().valor(),
                        d -> d.vencimento().mesReferencia(),
                        d -> d.vencimento().acao())
                .containsExactly(
                        tuple(
                                "Fatura Nubank",
                                LocalDate.of(2026, 11, 17),
                                true,
                                new BigDecimal("-200.00"),
                                NOVEMBRO,
                                Acao.PAGAR),
                        tuple(
                                "Fatura Nubank",
                                LocalDate.of(2026, 12, 17),
                                false,
                                new BigDecimal("-300.00"),
                                DEZEMBRO,
                                Acao.PAGAR),
                        tuple(
                                "Fatura Inter",
                                LocalDate.of(2026, 12, 28),
                                false,
                                new BigDecimal("-50.00"),
                                DEZEMBRO,
                                null));
        VencimentoDto fatura = lista.get(0);
        assertThat(fatura.vencimento().tipo()).isEqualTo(Tipo.FATURA);
        assertThat(fatura.vencimento().movimento()).isEqualTo(TipoMovimento.DESPESA);
        assertThat(fatura.vencimento().recorrenciaId()).isNull();
        assertThat(fatura.conta().id()).isEqualTo(conta);
        assertThat(fatura.cartao().id()).isEqualTo(nubank);
        assertThat(fatura.cartao().nome()).isEqualTo("Nubank");
        assertThat(fatura.categoria()).isNull();
    }

    @Test
    void netflixNoCartaoTemLinhaPropriaEFicaForaDoValorDaFatura() {
        UUID nubank = cartao("Nubank", 10, 17, DEZEMBRO);
        compra(nubank, "-300.00", LocalDate.of(2026, 12, 1), DEZEMBRO);
        Recorrencia netflix = recorrencia("Netflix", "-40.00", null, nubank, null, 5, DEZEMBRO, null);
        cenario.recorrencias.salvar(netflix);

        List<VencimentoDto> lista = vencimentos.executar();

        // A de 05/12 cai na fatura de dezembro; a de 05/01, na de janeiro, que vence depois do limite e não aparece
        assertThat(lista)
                .extracting(
                        d -> d.vencimento().nome(),
                        d -> d.vencimento().data(),
                        d -> d.vencimento().valor())
                .containsExactly(
                        tuple("Netflix", LocalDate.of(2026, 12, 5), new BigDecimal("-40.00")),
                        tuple("Fatura Nubank", LocalDate.of(2026, 12, 17), new BigDecimal("-300.00")),
                        tuple("Netflix", LocalDate.of(2027, 1, 5), new BigDecimal("-40.00")));
        VencimentoDto daNetflix = lista.get(0);
        assertThat(daNetflix.vencimento().tipo()).isEqualTo(Tipo.RECORRENCIA);
        assertThat(daNetflix.vencimento().acao()).isEqualTo(Acao.CONFIRMAR);
        assertThat(daNetflix.conta()).isNull();
        assertThat(daNetflix.cartao().nome()).isEqualTo("Nubank");
    }

    // ---------- usuários ----------

    @Test
    void semNadaPendenteVemVazio() {
        assertThat(vencimentos.executar()).isEmpty();
    }

    @Test
    void nadaDeOutroUsuario() {
        uma("Aluguel da Ana", "-800.00", 15, DEZEMBRO);
        UUID nubank = cartao("Nubank", 10, 17, DEZEMBRO);
        compra(nubank, "-300.00", LocalDate.of(2026, 12, 1), DEZEMBRO);

        cenario.entrarComo(cenario.bia);

        assertThat(vencimentos.executar()).isEmpty();
    }

    // ---------- auxiliares ----------

    private List<Vencimento> listar() {
        return vencimentos.executar().stream().map(VencimentoDto::vencimento).toList();
    }

    /** Uma ocorrência só, na conta, no mês dado. */
    private UUID uma(String nome, String valor, int dia, YearMonth mes) {
        Recorrencia recorrencia = recorrencia(nome, valor, conta, null, null, dia, mes, mes);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    private UUID mensal(String nome, String valor, int dia, YearMonth inicio, UUID naConta) {
        Recorrencia recorrencia = recorrencia(nome, valor, naConta, null, null, dia, inicio, null);
        cenario.recorrencias.salvar(recorrencia);
        return recorrencia.getId();
    }

    /** Pelo reconstituir: o caso de uso não aceita início antes do mês atual, e os atrasados precisam dele. */
    private Recorrencia recorrencia(
            String nome,
            String valor,
            UUID naConta,
            UUID noCartao,
            UUID categoria,
            int dia,
            YearMonth inicio,
            YearMonth fim) {
        BigDecimal reais = new BigDecimal(valor);
        TipoMovimento tipo = reais.signum() > 0 ? TipoMovimento.RECEITA : TipoMovimento.DESPESA;
        return Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                naConta,
                noCartao,
                categoria,
                nome,
                tipo,
                reais,
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(dia),
                inicio,
                fim,
                CenarioContas.AGORA);
    }

    private UUID cartao(String nome, int fecha, int vence, YearMonth primeiraFatura) {
        UUID id = UUID.randomUUID();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, cenario.ana, nome, conta, null, regras, primeiraFatura, false, CenarioContas.AGORA));
        return id;
    }

    private void compra(UUID cartao, String valor, LocalDate data, YearMonth fatura) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        cenario.compras.salvar(
                Compra.criar(doCartao, tipo, reais, 1, data, null, null, fatura, true, HOJE, cenario.clock));
    }
}
