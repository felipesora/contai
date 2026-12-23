package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.lancamento.dto.OutraContaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListarLancamentosUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final CriarTransferenciaUseCase criarTransferencia = new CriarTransferenciaUseCase(
            cenario.contasDoUsuario, cenario.lancamentos, cenario.recalculador, cenario.calendario, cenario.clock);
    private final ListarLancamentosUseCase listar =
            new ListarLancamentosUseCase(cenario.contasDoUsuario, cenario.lancamentos, cenario.categorias);

    @Test
    void trazSoOsLancamentosDoMesEmOrdemDeData() {
        // Data futura é recusada: o "outro mês" é novembro, e o SALDO_INICIAL vai para o dia mais antigo, 29/11
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        criar.executar(
                conta,
                TipoLancamento.DESPESA,
                new BigDecimal("-20.00"),
                LocalDate.of(2026, 12, 12),
                "Farmácia",
                null,
                false);
        criar.executar(
                conta,
                TipoLancamento.RECEITA,
                new BigDecimal("4000.00"),
                LocalDate.of(2026, 12, 5),
                "Salário",
                null,
                false);
        criar.executar(
                conta,
                TipoLancamento.DESPESA,
                new BigDecimal("-90.00"),
                LocalDate.of(2026, 11, 29),
                "Novembro",
                null,
                false);

        List<LancamentoDto> dezembro = listar.executar(conta, YearMonth.of(2026, 12));
        List<LancamentoDto> novembro = listar.executar(conta, YearMonth.of(2026, 11));

        assertThat(dezembro).extracting(LancamentoDto::descricao).containsExactly("Salário", "Farmácia");
        assertThat(novembro)
                .extracting(LancamentoDto::tipo)
                .containsExactly(TipoLancamento.SALDO_INICIAL, TipoLancamento.DESPESA);
        assertThat(novembro.get(0).valor()).isEqualByComparingTo("190.00");
    }

    @Test
    void transferenciaVemComAOutraContaNasDuasPontas() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        criarTransferencia.executar(nubank, inter, new BigDecimal("300.00"), HOJE, "Reserva", false, false);
        criar.executar(nubank, TipoLancamento.DESPESA, new BigDecimal("-10.00"), HOJE, "Mercado", null, false);

        List<LancamentoDto> doNubank = listar.executar(nubank, YearMonth.from(HOJE));
        List<LancamentoDto> doInter = listar.executar(inter, YearMonth.from(HOJE));

        assertThat(linhaDeTransferencia(doNubank).outraConta())
                .isEqualTo(new OutraContaDto(inter, "Inter", TipoConta.CORRENTE));
        assertThat(linhaDeTransferencia(doInter).outraConta())
                .isEqualTo(new OutraContaDto(nubank, "Nubank", TipoConta.CORRENTE));
        assertThat(doNubank)
                .filteredOn(l -> l.tipo() != TipoLancamento.TRANSFERENCIA)
                .extracting(LancamentoDto::outraConta)
                .containsOnlyNulls();
    }

    @Test
    void outraContaArquivadaAindaApareceComONome() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID reserva = cenario.conta("Reserva antiga", "0.00");
        criarTransferencia.executar(nubank, reserva, new BigDecimal("300.00"), HOJE, null, false, false);
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(reserva);

        List<LancamentoDto> doNubank = listar.executar(nubank, YearMonth.from(HOJE));

        assertThat(linhaDeTransferencia(doNubank).outraConta())
                .isEqualTo(new OutraContaDto(reserva, "Reserva antiga", TipoConta.CORRENTE));
    }

    /** Uma linha de outro usuário com o mesmo transferenciaId não pode vazar a conta dele. */
    @Test
    void naoMostraContaDeOutroUsuario() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        UUID transferenciaId = criarTransferencia
                .executar(nubank, inter, new BigDecimal("300.00"), HOJE, null, false, false)
                .transferenciaId();
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Conta da Bia", "0.00");
        cenario.lancamentos.salvar(Lancamento.reconstituir(
                UUID.randomUUID(),
                cenario.bia,
                contaDaBia,
                TipoLancamento.TRANSFERENCIA,
                new BigDecimal("300.00"),
                HOJE,
                null,
                transferenciaId,
                null,
                false,
                CenarioContas.AGORA));
        cenario.entrarComo(cenario.ana);

        List<LancamentoDto> doNubank = listar.executar(nubank, YearMonth.from(HOJE));

        assertThat(linhaDeTransferencia(doNubank).outraConta())
                .isEqualTo(new OutraContaDto(inter, "Inter", TipoConta.CORRENTE));
    }

    private static LancamentoDto linhaDeTransferencia(List<LancamentoDto> extrato) {
        return extrato.stream()
                .filter(l -> l.tipo() == TipoLancamento.TRANSFERENCIA)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> listar.executar(contaDaBia, YearMonth.of(2026, 12)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void cadaReceitaOuDespesaVemComACategoriaMesmoArquivada() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID antiga = cenario.categoria("Antiga", TipoCategoria.DESPESA);
        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-10.00"), HOJE, "Feira", mercado, false);
        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-20.00"), HOJE, "Velha", antiga, false);
        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-30.00"), HOJE, "Solta", null, false);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(antiga);

        List<LancamentoDto> extrato = listar.executar(conta, YearMonth.from(HOJE));

        assertThat(extrato)
                .filteredOn(l -> l.tipo() == TipoLancamento.DESPESA)
                .extracting(
                        LancamentoDto::descricao,
                        l -> l.categoria() == null ? null : l.categoria().nome())
                .containsExactlyInAnyOrder(tuple("Feira", "Mercado"), tuple("Velha", "Antiga"), tuple("Solta", null));
        assertThat(extrato)
                .filteredOn(l -> l.tipo() == TipoLancamento.SALDO_INICIAL)
                .singleElement()
                .extracting(LancamentoDto::categoria)
                .isNull();
    }
}
