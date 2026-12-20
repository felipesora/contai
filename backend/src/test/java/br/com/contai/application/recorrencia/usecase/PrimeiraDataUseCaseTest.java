package br.com.contai.application.recorrencia.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.PrimeiraOcorrencia;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

/** Hoje é 14/12/2026 em São Paulo ({@link CenarioContas}), embora em UTC já seja 15/12. */
class PrimeiraDataUseCaseTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private final CenarioContas cenario = new CenarioContas();
    private final PrimeiraDataUseCase primeiraData = new PrimeiraDataUseCase(cenario.calendario);

    private PrimeiraOcorrencia mensal(TipoMovimento tipo, RegraDeData regra, YearMonth inicio) {
        return primeiraData.executar(tipo, Frequencia.MENSAL, null, regra, false, inicio);
    }

    @Test
    void receitaNoQuintoDiaUtilDeDezembroJaPassou() {
        assertThat(mensal(TipoMovimento.RECEITA, RegraDeData.diaUtil(5), DEZEMBRO))
                .isEqualTo(new PrimeiraOcorrencia(DEZEMBRO, LocalDate.of(2026, 12, 4), true));
    }

    @Test
    void receitaNoQuintoDiaUtilComecandoEmJaneiroAindaNaoPassou() {
        assertThat(mensal(TipoMovimento.RECEITA, RegraDeData.diaUtil(5), JANEIRO))
                .isEqualTo(new PrimeiraOcorrencia(JANEIRO, LocalDate.of(2027, 1, 7), false));
    }

    @Test
    void despesaNoQuintoDiaUtilCaiEmOutroDiaPorqueSabadoNaoConta() {
        assertThat(mensal(TipoMovimento.DESPESA, RegraDeData.diaUtil(5), DEZEMBRO))
                .isEqualTo(new PrimeiraOcorrencia(DEZEMBRO, LocalDate.of(2026, 12, 7), true));
    }

    @Test
    void hojeAindaNaoPassou() {
        // Pelo relógio UTC já seria 15/12, e o dia 14 teria passado
        assertThat(mensal(TipoMovimento.DESPESA, RegraDeData.diaFixo(14), DEZEMBRO))
                .isEqualTo(new PrimeiraOcorrencia(DEZEMBRO, CenarioContas.HOJE, false));
    }

    @Test
    void anualComecaNoProximoMesDoAnoAPartirDoInicio() {
        PrimeiraOcorrencia primeira = primeiraData.executar(
                TipoMovimento.DESPESA, Frequencia.ANUAL, 1, RegraDeData.diaFixo(15), false, DEZEMBRO);

        assertThat(primeira).isEqualTo(new PrimeiraOcorrencia(JANEIRO, LocalDate.of(2027, 1, 15), false));
    }

    @Test
    void anualNoMesDoInicioUsaOProprioInicio() {
        PrimeiraOcorrencia primeira = primeiraData.executar(
                TipoMovimento.DESPESA, Frequencia.ANUAL, 12, RegraDeData.diaFixo(1), false, DEZEMBRO);

        assertThat(primeira).isEqualTo(new PrimeiraOcorrencia(DEZEMBRO, LocalDate.of(2026, 12, 1), true));
    }

    @Test
    void anualComInicioDepoisDoMesDoAnoVaiParaOAnoSeguinte() {
        PrimeiraOcorrencia primeira = primeiraData.executar(
                TipoMovimento.DESPESA, Frequencia.ANUAL, 1, RegraDeData.diaFixo(15), false, YearMonth.of(2027, 2));

        assertThat(primeira.mesReferencia()).isEqualTo(YearMonth.of(2028, 1));
    }

    @Test
    void recusaComAsMesmasMensagensDaCriacao() {
        RegraDeData regra = RegraDeData.diaFixo(10);
        assertThatThrownBy(() -> primeiraData.executar(null, Frequencia.MENSAL, null, regra, false, DEZEMBRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Informe se a recorrência é receita ou despesa.");
        assertThatThrownBy(() -> primeiraData.executar(TipoMovimento.DESPESA, null, null, regra, false, DEZEMBRO))
                .hasMessage("Informe a frequência: mensal ou anual.");
        assertThatThrownBy(() -> primeiraData.executar(
                        TipoMovimento.DESPESA, Frequencia.ANUAL, 13, regra, false, DEZEMBRO))
                .hasMessage("Informe o mês do ano da recorrência anual, de 1 a 12.");
        assertThatThrownBy(() -> primeiraData.executar(
                        TipoMovimento.DESPESA, Frequencia.MENSAL, 3, regra, false, DEZEMBRO))
                .hasMessage("A recorrência mensal não tem mês do ano.");
        assertThatThrownBy(() -> primeiraData.executar(
                        TipoMovimento.DESPESA, Frequencia.MENSAL, null, null, false, DEZEMBRO))
                .hasMessage("Informe em que dia a recorrência cai.");
        assertThatThrownBy(() -> primeiraData.executar(
                        TipoMovimento.DESPESA, Frequencia.MENSAL, null, regra, false, null))
                .hasMessage("Informe o mês de início.");
        assertThatThrownBy(() -> primeiraData.executar(
                        TipoMovimento.DESPESA, Frequencia.MENSAL, null, regra, false, YearMonth.of(2026, 11)))
                .hasMessage("O início deve ser o mês atual ou um mês futuro.");
    }

    @Test
    void noCartaoADataNaoPassaParaDiaDeBanco() {
        // 15/08/2027 é domingo
        YearMonth agosto = YearMonth.of(2027, 8);
        RegraDeData dia15 = RegraDeData.diaFixo(15);

        assertThat(netflix(dia15, true, agosto).data()).isEqualTo(LocalDate.of(2027, 8, 15));
        assertThat(netflix(dia15, false, agosto).data()).isEqualTo(LocalDate.of(2027, 8, 16));
    }

    private PrimeiraOcorrencia netflix(RegraDeData regra, boolean noCartao, YearMonth inicio) {
        return primeiraData.executar(TipoMovimento.DESPESA, Frequencia.MENSAL, null, regra, noCartao, inicio);
    }
}
