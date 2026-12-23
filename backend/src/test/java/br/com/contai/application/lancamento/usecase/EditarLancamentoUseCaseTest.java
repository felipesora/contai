package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EditarLancamentoUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);
    private final EditarLancamentoUseCase editar = new EditarLancamentoUseCase(
            new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado),
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario);

    @Test
    void moverDeDepoisParaAntesDaReferenciaPassaAEstarNoSaldoInformado() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID despesa = criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, null, false)
                .id();
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");

        editar.executar(despesa, new BigDecimal("-50.00"), LocalDate.of(2026, 12, 8), null, null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(LocalDate.of(2026, 12, 8));
    }

    @Test
    void moverDeAntesParaDepoisDaReferenciaPassaAMudarOSaldo() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID salario = criar.executar(
                        conta,
                        TipoLancamento.RECEITA,
                        new BigDecimal("4000.00"),
                        LocalDate.of(2026, 12, 5),
                        null,
                        null,
                        false)
                .id();

        editar.executar(salario, new BigDecimal("4000.00"), HOJE, null, null, false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(DIA_10);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("8100.00");
    }

    @Test
    void dataDeAmanhaERecusadaENadaMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        UUID despesa = criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, null, false)
                .id();

        assertThatThrownBy(() -> editar.executar(despesa, new BigDecimal("-50.00"), AMANHA, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");
        assertThat(cenario.lancamentos
                        .buscarPorId(despesa, cenario.ana)
                        .orElseThrow()
                        .getData())
                .isEqualTo(HOJE);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("950.00");
    }

    @Test
    void dataDeHojeEAceitaAs22hDeSaoPaulo() {
        UUID conta = cenario.conta("Nubank", "1000.00", DIA_10);
        UUID despesa = criar.executar(
                        conta,
                        TipoLancamento.DESPESA,
                        new BigDecimal("-50.00"),
                        LocalDate.of(2026, 12, 12),
                        null,
                        null,
                        false)
                .id();

        editar.executar(despesa, new BigDecimal("-80.00"), HOJE, null, null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("920.00");
    }

    @Test
    void saldoInicialNaoEEditado() {
        UUID conta = cenario.conta("Nubank", "100.00");
        UUID saldoInicial = cenario.saldoInicial(conta).getId();

        assertThatThrownBy(() -> editar.executar(saldoInicial, BigDecimal.ONE, HOJE, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    @Test
    void lancamentoDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00", DIA_10);
        UUID lancamentoDaBia = criar.executar(
                        contaDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false)
                .id();
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> editar.executar(lancamentoDaBia, BigDecimal.ONE, HOJE, null, null, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.saldo(contaDaBia)).isEqualByComparingTo("20.00");
    }

    // ---------- categoria (ADR 0024) ----------

    private final ArquivarCategoriaUseCase arquivarCategoria =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    private UUID despesaCom(UUID conta, UUID categoriaId) {
        return criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, categoriaId, false)
                .id();
    }

    private LancamentoDto editarCategoria(UUID lancamento, UUID categoriaId) {
        return editar.executar(lancamento, new BigDecimal("-60.00"), HOJE, null, categoriaId, false);
    }

    private UUID categoriaGuardada(UUID lancamento) {
        return cenario.lancamentos
                .buscarPorId(lancamento, cenario.ana)
                .orElseThrow()
                .getCategoriaId();
    }

    @Test
    void trocaACategoria() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);

        LancamentoDto editado = editarCategoria(despesa, lazer);

        assertThat(editado.categoria().nome()).isEqualTo("Lazer");
        assertThat(categoriaGuardada(despesa)).isEqualTo(lazer);
    }

    @Test
    void categoriaNulaTiraACategoria() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID despesa = despesaCom(conta, cenario.categoria("Mercado", TipoCategoria.DESPESA));

        LancamentoDto editado = editarCategoria(despesa, null);

        assertThat(editado.categoria()).isNull();
        assertThat(categoriaGuardada(despesa)).isNull();
    }

    @Test
    void mantemACategoriaQueFoiArquivadaDepoisDeLancar() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);
        arquivarCategoria.executar(mercado);

        LancamentoDto editado = editarCategoria(despesa, mercado);

        assertThat(editado.categoria().nome()).isEqualTo("Mercado");
        assertThat(editado.valor()).isEqualByComparingTo("-60.00");
        assertThat(categoriaGuardada(despesa)).isEqualTo(mercado);
    }

    @Test
    void trocarParaOutraCategoriaArquivadaE422ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID antiga = cenario.categoria("Antiga", TipoCategoria.DESPESA);
        arquivarCategoria.executar(antiga);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> editarCategoria(despesa, antiga))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
        assertThat(categoriaGuardada(despesa)).isEqualTo(mercado);
    }

    @Test
    void categoriaDeOutroTipoE422ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> editarCategoria(despesa, salario)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(categoriaGuardada(despesa)).isEqualTo(mercado);
    }

    @Test
    void categoriaInexistenteE404ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> editarCategoria(despesa, UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(categoriaGuardada(despesa)).isEqualTo(mercado);
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoMuda() {
        cenario.entrarComo(cenario.bia);
        UUID mercadoDaBia = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID despesa = despesaCom(conta, null);

        assertThatThrownBy(() -> editarCategoria(despesa, mercadoDaBia))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(categoriaGuardada(despesa)).isNull();
    }

    @Test
    void receitaAntigaEmContaDeInvestimentoNaoEEditada() {
        UUID conta = cenario.conta("CDB", "1000.00", DIA_10);
        UUID receita = criar.executar(conta, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false)
                .id();
        cenario.virarInvestimento(conta);

        assertThatThrownBy(() -> editar.executar(receita, new BigDecimal("20.00"), HOJE, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Use aplicação ou resgate.");
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("1010.00");
    }
}
