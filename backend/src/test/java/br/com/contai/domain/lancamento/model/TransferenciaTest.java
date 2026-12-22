package br.com.contai.domain.lancamento.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransferenciaTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();
    private final UUID nubank = UUID.randomUUID();
    private final UUID inter = UUID.randomUUID();

    private Transferencia transferir(UUID origem, UUID destino, String valor) {
        return Transferencia.criar(
                userId, origem, destino, new BigDecimal(valor), DIA_14, "Reserva", false, false, DIA_14, clock);
    }

    @Test
    void criaSaidaNegativaNaOrigemEEntradaPositivaNoDestino() {
        Transferencia t = transferir(nubank, inter, "500.00");

        assertThat(t.saida().getContaId()).isEqualTo(nubank);
        assertThat(t.saida().getValor()).isEqualByComparingTo("-500.00");
        assertThat(t.entrada().getContaId()).isEqualTo(inter);
        assertThat(t.entrada().getValor()).isEqualByComparingTo("500.00");
        assertThat(t.saida().getTipo()).isEqualTo(TipoLancamento.TRANSFERENCIA);
        assertThat(t.entrada().getTipo()).isEqualTo(TipoLancamento.TRANSFERENCIA);
    }

    @Test
    void asDuasLinhasTemOMesmoTransferenciaId() {
        Transferencia t = transferir(nubank, inter, "500.00");

        assertThat(t.transferenciaId()).isNotNull();
        assertThat(t.entrada().getTransferenciaId()).isEqualTo(t.saida().getTransferenciaId());
    }

    @Test
    void cadaTransferenciaTemSeuProprioId() {
        Transferencia primeira = transferir(nubank, inter, "500.00");
        Transferencia segunda = transferir(nubank, inter, "500.00");

        assertThat(primeira.transferenciaId()).isNotEqualTo(segunda.transferenciaId());
    }

    @Test
    void recusaOrigemIgualAoDestino() {
        assertThatThrownBy(() -> transferir(nubank, nubank, "500.00")).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void recusaDataDepoisDeHoje() {
        assertThatThrownBy(() -> Transferencia.criar(
                        userId,
                        nubank,
                        inter,
                        new BigDecimal("500.00"),
                        DIA_14.plusDays(1),
                        null,
                        false,
                        false,
                        DIA_14,
                        clock))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-500.00"})
    void recusaValorQueNaoEPositivo(String valor) {
        assertThatThrownBy(() -> transferir(nubank, inter, valor)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void umaLinhaNaoEEditadaSozinha() {
        Transferencia t = transferir(nubank, inter, "500.00");

        assertThatThrownBy(() -> t.saida().editar(new BigDecimal("-100.00"), DIA_14, null, null, false, DIA_14))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void editarMudaAsDuasLinhasJuntas() {
        Transferencia t = transferir(nubank, inter, "500.00");

        t.editar(new BigDecimal("320.00"), DIA_14.minusDays(1), "Aporte", null, null, DIA_14);

        assertThat(t.saida().getValor()).isEqualByComparingTo("-320.00");
        assertThat(t.entrada().getValor()).isEqualByComparingTo("320.00");
        assertThat(t.saida().getData()).isEqualTo(DIA_14.minusDays(1));
        assertThat(t.entrada().getDescricao()).isEqualTo("Aporte");
    }

    @Test
    void cadaLinhaGuardaARespostaDaSuaConta() {
        Transferencia t = Transferencia.criar(
                userId, nubank, inter, new BigDecimal("500.00"), DIA_14, null, true, false, DIA_14, clock);
        assertThat(t.saida().isIncluidoNoSaldoInicial()).isTrue();
        assertThat(t.entrada().isIncluidoNoSaldoInicial()).isFalse();

        t.editar(new BigDecimal("500.00"), DIA_14, null, null, true, DIA_14);
        assertThat(t.saida().isIncluidoNoSaldoInicial()).isTrue();
        assertThat(t.entrada().isIncluidoNoSaldoInicial()).isTrue();

        t.editar(new BigDecimal("500.00"), DIA_14, null, false, null, DIA_14);
        assertThat(t.saida().isIncluidoNoSaldoInicial()).isFalse();
        assertThat(t.entrada().isIncluidoNoSaldoInicial()).isTrue();
    }

    @Test
    void editarComValorInvalidoNaoMudaNenhumaLinha() {
        Transferencia t = transferir(nubank, inter, "500.00");

        assertThatThrownBy(() -> t.editar(BigDecimal.ZERO, DIA_14, null, null, null, DIA_14))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(t.saida().getValor()).isEqualByComparingTo("-500.00");
        assertThat(t.entrada().getValor()).isEqualByComparingTo("500.00");
    }

    @Test
    void editarComDataDepoisDeHojeNaoMudaNenhumaLinha() {
        Transferencia t = transferir(nubank, inter, "500.00");

        assertThatThrownBy(() -> t.editar(new BigDecimal("100.00"), DIA_14.plusDays(1), null, null, null, DIA_14))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");

        assertThat(t.saida().getValor()).isEqualByComparingTo("-500.00");
        assertThat(t.saida().getData()).isEqualTo(DIA_14);
        assertThat(t.entrada().getData()).isEqualTo(DIA_14);
    }

    @Test
    void deLinhasRemontaOParEmQualquerOrdem() {
        Transferencia original = transferir(nubank, inter, "500.00");

        Transferencia remontada = Transferencia.deLinhas(List.of(original.entrada(), original.saida()));

        assertThat(remontada.saida()).isSameAs(original.saida());
        assertThat(remontada.entrada()).isSameAs(original.entrada());
    }

    @Test
    void deLinhasRecusaUmaLinhaSo() {
        Transferencia original = transferir(nubank, inter, "500.00");

        assertThatThrownBy(() -> Transferencia.deLinhas(List.of(original.saida())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recusaMontarParComLinhasDeTransferenciasDiferentes() {
        Transferencia primeira = transferir(nubank, inter, "500.00");
        Transferencia segunda = transferir(nubank, inter, "500.00");

        assertThatThrownBy(() -> new Transferencia(primeira.saida(), segunda.entrada()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
