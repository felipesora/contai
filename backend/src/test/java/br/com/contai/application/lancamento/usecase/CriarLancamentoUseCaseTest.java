package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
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

class CriarLancamentoUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final CriarLancamentoUseCase criar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    @Test
    void exemploDoDocSalarioAnteriorNaoMudaOSaldoAtual() {
        UUID conta = cenario.conta("Nubank", "4100.00");

        criar.executar(
                conta,
                TipoLancamento.RECEITA,
                new BigDecimal("4000.00"),
                LocalDate.of(2026, 12, 5),
                "Salário",
                null,
                false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("100.00");
        assertThat(cenario.saldoInicial(conta).getData()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }

    @Test
    void lancamentoPosteriorMudaOSaldoAtual() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);

        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, "Mercado", null, false);

        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo("4100.00");
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4050.00");
    }

    @Test
    void noDiaDaReferenciaSegueARespostaDoUsuario() {
        UUID conta = cenario.conta("Nubank", "4100.00");

        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, "Já no saldo", null, true);
        criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-30.00"), HOJE, "Ainda não", null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4070.00");
    }

    /** O relógio do cenário marca 22h de 14/12 em São Paulo, que já é 15/12 em UTC. */
    @Test
    void dataDeAmanhaERecusadaMesmoQuandoEmUtcJaEAmanha() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        assertThatThrownBy(() -> criar.executar(
                        conta, TipoLancamento.DESPESA, new BigDecimal("-300.00"), AMANHA, "Aluguel", null, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data não pode ser depois de hoje.");
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("1000.00");
    }

    @Test
    void dataDeHojeEAceitaAs22hDeSaoPaulo() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        criar.executar(conta, TipoLancamento.RECEITA, new BigDecimal("50.00"), HOJE, null, null, false);

        assertThat(cenario.saldo(conta)).isEqualByComparingTo("1050.00");
    }

    @Test
    void contaArquivadaNaoRecebeLancamento() {
        UUID conta = cenario.conta("Nubank", "100.00");
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(conta);

        assertThatThrownBy(() -> criar.executar(conta, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void contaDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Inter", "10.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() ->
                        criar.executar(contaDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.lancamentosDaConta(contaDaBia)).hasSize(1);
    }

    // ---------- categoria (ADR 0024) ----------

    private final ArquivarCategoriaUseCase arquivarCategoria =
            new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias);

    private LancamentoDto despesaCom(UUID conta, UUID categoriaId) {
        return criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, categoriaId, false);
    }

    @Test
    void comCategoriaGuardaEDevolveONome() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);

        LancamentoDto criado = despesaCom(conta, mercado);

        assertThat(criado.categoria().id()).isEqualTo(mercado);
        assertThat(criado.categoria().nome()).isEqualTo("Mercado");
        assertThat(cenario.lancamentos
                        .buscarPorId(criado.id(), cenario.ana)
                        .orElseThrow()
                        .getCategoriaId())
                .isEqualTo(mercado);
    }

    @Test
    void semCategoriaFicaSemCategoria() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        LancamentoDto criado = despesaCom(conta, null);

        assertThat(criado.categoria()).isNull();
    }

    @Test
    void categoriaInexistenteE404ENaoGrava() {
        UUID conta = cenario.conta("Nubank", "1000.00");

        assertThatThrownBy(() -> despesaCom(conta, UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Categoria não encontrada.");
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoGrava() {
        cenario.entrarComo(cenario.bia);
        UUID mercadoDaBia = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);
        UUID conta = cenario.conta("Nubank", "1000.00");

        assertThatThrownBy(() -> despesaCom(conta, mercadoDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void categoriaDeOutroTipoE422ENaoGrava() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);

        assertThatThrownBy(() -> despesaCom(conta, salario))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Salário é de receita, e este lançamento é uma despesa.");
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void categoriaArquivadaE422ENaoGrava() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID antiga = cenario.categoria("Antiga", TipoCategoria.DESPESA);
        arquivarCategoria.executar(antiga);

        assertThatThrownBy(() -> despesaCom(conta, antiga))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
        assertThat(cenario.lancamentosDaConta(conta)).hasSize(1);
    }

    @Test
    void contaDeInvestimentoNaoRecebeReceitaNemDespesa() {
        UUID cdb = cenario.contaDeInvestimento("CDB", "1000.00");

        assertThatThrownBy(() -> criar.executar(cdb, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Conta de investimento não recebe receita nem despesa. Use aplicação ou resgate.");
        assertThatThrownBy(() ->
                        criar.executar(cdb, TipoLancamento.DESPESA, BigDecimal.TEN.negate(), HOJE, null, null, false))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.lancamentosDaConta(cdb)).hasSize(1);
    }

    @Test
    void contaDeInvestimentoDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID cdbDaBia = cenario.contaDeInvestimento("CDB", "1000.00");
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(
                        () -> criar.executar(cdbDaBia, TipoLancamento.RECEITA, BigDecimal.TEN, HOJE, null, null, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
