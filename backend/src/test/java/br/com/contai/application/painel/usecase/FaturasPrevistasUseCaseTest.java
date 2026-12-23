package br.com.contai.application.painel.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.painel.dto.FaturaPrevistaDto;
import br.com.contai.application.recorrencia.usecase.ConfirmarPrevistoNoCartaoUseCase;
import br.com.contai.application.recorrencia.usecase.PularPrevistoUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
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
 * Hoje é 22/12/2026, como no exemplo da issue #255. O Nubank fecha 4 e vence 11: a fatura de 12/2026 fechou em 04/12, e
 * a atual, de 01/2027, fecha em 04/01 e vence em 11/01.
 */
class FaturasPrevistasUseCaseTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-22T15:00:00Z"), ZoneOffset.UTC);
    private static final Calendario CALENDARIO = new Calendario(RELOGIO);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 22);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Conta corrente", "3000.00", LocalDate.of(2026, 10, 1));
    private final UUID nubank = cartao("Nubank", 4, 11, NOVEMBRO);

    private final FaturasPrevistasUseCase previstas = new FaturasPrevistasUseCase(
            new CompromissosPendentes(
                    cenario.recorrencias,
                    cenario.ocorrencias,
                    cenario.cartoes,
                    cenario.compras,
                    cenario.faturas,
                    cenario.usuarioLogado),
            CALENDARIO);
    private final ConfirmarPrevistoNoCartaoUseCase confirmar = new ConfirmarPrevistoNoCartaoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.ocorrencias,
            CALENDARIO,
            RELOGIO);
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);

    // ---------- o que entra ----------

    @Test
    void exemploDaIssue() {
        compra(nubank, "-500.00", LocalDate.of(2026, 12, 20), JANEIRO);
        UUID streaming = uma("Streaming", "-40.00", nubank, 15, DEZEMBRO);
        confirmar.executar(streaming, DEZEMBRO, new BigDecimal("-40.00"), LocalDate.of(2026, 12, 15), nubank);
        uma("Academia", "-90.00", nubank, 28, DEZEMBRO);
        uma("Música", "-20.00", nubank, 2, JANEIRO);
        uma("Jogo", "-60.00", nubank, 10, JANEIRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-650.00", "-110.00", 2));
    }

    @Test
    void puladaNaoEntra() {
        UUID academia = uma("Academia", "-90.00", nubank, 28, DEZEMBRO);
        pular.executar(academia, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "0.00", "0.00", 0));
    }

    @Test
    void semRecorrenciaEOTotalDaFatura() {
        compra(nubank, "-500.00", LocalDate.of(2026, 12, 20), JANEIRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-500.00", "0.00", 0));
    }

    @Test
    void naVesperaDoFechamentoEntraENoDiaVaiParaAProxima() {
        uma("Véspera", "-10.00", nubank, 3, JANEIRO);
        uma("No dia", "-70.00", nubank, 4, JANEIRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-10.00", "-10.00", 1));
    }

    // ---------- faturas anteriores ----------

    @Test
    void atrasadaDeFaturaFechadaENaoPagaNaoEntraNaAtual() {
        compra(nubank, "-100.00", LocalDate.of(2026, 11, 20), DEZEMBRO);
        uma("Atrasada", "-30.00", nubank, 2, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "0.00", "0.00", 0));
    }

    @Test
    void atrasadaDeFaturaPagaEntraNaAtualOndeAConfirmacaoAColocaria() {
        cenario.pagarFatura(nubank, DEZEMBRO);
        uma("Atrasada", "-30.00", nubank, 2, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-30.00", "-30.00", 1));
    }

    @Test
    void creditoDaAnteriorAbate() {
        compra(nubank, "100.00", LocalDate.of(2026, 11, 20), DEZEMBRO);
        compra(nubank, "-300.00", LocalDate.of(2026, 12, 20), JANEIRO);
        uma("Academia", "-90.00", nubank, 28, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-290.00", "-90.00", 1));
    }

    @Test
    void pendenteNaAnteriorDiminuiOCreditoMesmoSemRecorrenciaNaAtual() {
        compra(nubank, "100.00", LocalDate.of(2026, 11, 20), DEZEMBRO);
        compra(nubank, "-300.00", LocalDate.of(2026, 12, 20), JANEIRO);
        uma("Atrasada", "-30.00", nubank, 2, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-230.00", "0.00", 0));
    }

    @Test
    void aFavorDaPessoaMostraOCredito() {
        compra(nubank, "100.00", LocalDate.of(2026, 12, 20), JANEIRO);
        uma("Academia", "-90.00", nubank, 28, DEZEMBRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "10.00", "-90.00", 1));
    }

    // ---------- o limite de data ----------

    @Test
    void alcancaAFaturaQueVenceDepoisDe30Dias() {
        // Fecha em 28/12 e vence em 27/01, daqui a 36 dias
        UUID itau = cartao("Itaú", 28, 27, NOVEMBRO);
        uma("Streaming", "-40.00", itau, 27, DEZEMBRO);

        assertThat(previstas.executar())
                .containsExactly(
                        prevista(nubank, JANEIRO, "0.00", "0.00", 0), prevista(itau, JANEIRO, "-40.00", "-40.00", 1));
    }

    @Test
    void alcancaOVencimentoAjustadoParaOMesSeguinte() {
        ajustar(nubank, JANEIRO, new AjusteDeDatas(LocalDate.of(2027, 1, 8), LocalDate.of(2027, 2, 10)));
        uma("Pelo fechamento ajustado", "-40.00", nubank, 7, JANEIRO);

        assertThat(previstas.executar()).containsExactly(prevista(nubank, JANEIRO, "-40.00", "-40.00", 1));
    }

    // ---------- quais cartões ----------

    @Test
    void asRecorrenciasDeUmCartaoNaoEntramNoOutro() {
        UUID itau = cartao("Itaú", 5, 12, NOVEMBRO);
        uma("Academia", "-90.00", nubank, 28, DEZEMBRO);
        uma("Streaming", "-40.00", itau, 28, DEZEMBRO);
        uma("Música", "-20.00", itau, 2, JANEIRO);

        assertThat(previstas.executar())
                .containsExactlyInAnyOrder(
                        prevista(nubank, JANEIRO, "-90.00", "-90.00", 1),
                        prevista(itau, JANEIRO, "-60.00", "-60.00", 2));
    }

    @Test
    void faturaAtualJaPagaNaoTemPrevisao() {
        cenario.pagarFatura(nubank, JANEIRO);
        uma("Academia", "-90.00", nubank, 28, DEZEMBRO);

        assertThat(previstas.executar()).isEmpty();
    }

    @Test
    void comAPrimeiraFaturaDepoisDaAbertaAAtualEAPrimeira() {
        UUID novo = cartao("Novo", 4, 11, FEVEREIRO);
        uma("Academia", "-90.00", novo, 28, DEZEMBRO);

        assertThat(previstas.executar())
                .extracting(FaturaPrevistaDto::cartaoId, FaturaPrevistaDto::mesReferencia)
                .containsExactly(tuple(nubank, JANEIRO), tuple(novo, FEVEREIRO));
    }

    @Test
    void cartaoArquivadoFicaDeFora() {
        UUID antigo = cartao(cenario.ana, "Antigo", 4, 11, NOVEMBRO, true);
        uma("Academia", "-90.00", antigo, 28, DEZEMBRO);

        assertThat(previstas.executar()).extracting(FaturaPrevistaDto::cartaoId).containsExactly(nubank);
    }

    @Test
    void umUsuarioNaoVeAPrevisaoDoOutro() {
        UUID daBia = cartao(cenario.bia, "Da Bia", 4, 11, NOVEMBRO, false);

        assertThat(previstas.executar()).extracting(FaturaPrevistaDto::cartaoId).containsExactly(nubank);
        cenario.entrarComo(cenario.bia);
        assertThat(previstas.executar()).extracting(FaturaPrevistaDto::cartaoId).containsExactly(daBia);
    }

    private static FaturaPrevistaDto prevista(
            UUID cartao, YearMonth mes, String total, String recorrencias, int quantidade) {
        return new FaturaPrevistaDto(cartao, mes, new BigDecimal(total), new BigDecimal(recorrencias), quantidade);
    }

    /** Uma ocorrência só, no cartão, no mês dado. Pelo reconstituir, que aceita as que já estão atrasadas. */
    private UUID uma(String nome, String valor, UUID noCartao, int dia, YearMonth mes) {
        UUID id = UUID.randomUUID();
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                id,
                cenario.ana,
                null,
                noCartao,
                null,
                nome,
                TipoMovimento.DESPESA,
                new BigDecimal(valor),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(dia),
                mes,
                mes,
                CenarioContas.AGORA));
        return id;
    }

    private UUID cartao(String nome, int fecha, int vence, YearMonth primeiraFatura) {
        return cartao(cenario.ana, nome, fecha, vence, primeiraFatura, false);
    }

    private UUID cartao(UUID dono, String nome, int fecha, int vence, YearMonth primeiraFatura, boolean arquivado) {
        UUID id = UUID.randomUUID();
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(fecha), RegraDeData.diaFixo(vence));
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, dono, nome, conta, null, regras, primeiraFatura, arquivado, CenarioContas.AGORA));
        return id;
    }

    private void compra(UUID cartao, String valor, LocalDate data, YearMonth fatura) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        BigDecimal reais = new BigDecimal(valor);
        TipoCompra tipo = reais.signum() < 0 ? TipoCompra.COMPRA : TipoCompra.ESTORNO;
        cenario.compras.salvar(Compra.criar(doCartao, tipo, reais, 1, data, null, null, fatura, true, HOJE, RELOGIO));
    }

    private void ajustar(UUID cartao, YearMonth mes, AjusteDeDatas ajuste) {
        Cartao doCartao = cenario.cartoes.guardado(cartao).orElseThrow();
        cenario.faturas.salvar(FaturaGravada.nova(doCartao, mes, RELOGIO).comAjuste(ajuste));
    }
}
