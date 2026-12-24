package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Cada linha da tabela da issue #136. */
class TrocarCategoriaUseCaseTest {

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
    private final TrocarCategoriaUseCase trocar = new TrocarCategoriaUseCase(
            new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado),
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos);

    private UUID despesaCom(UUID conta, UUID categoria) {
        return criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, "Feira", categoria, false)
                .id();
    }

    private Lancamento guardado(UUID lancamento) {
        return cenario.lancamentos.todos().stream()
                .filter(l -> l.getId().equals(lancamento))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void categoriaValidaTrocaEDevolveOLancamento() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);

        LancamentoDto trocado = trocar.executar(despesa, lazer);

        assertThat(trocado.id()).isEqualTo(despesa);
        assertThat(trocado.categoria().id()).isEqualTo(lazer);
        assertThat(trocado.categoria().nome()).isEqualTo("Lazer");
        assertThat(trocado.valor()).isEqualByComparingTo("-50.00");
        assertThat(trocado.descricao()).isEqualTo("Feira");
        assertThat(guardado(despesa).getCategoriaId()).isEqualTo(lazer);
    }

    @Test
    void receitaRecebeCategoriaDeReceita() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        UUID receita = criar.executar(conta, TipoLancamento.RECEITA, new BigDecimal("4000.00"), HOJE, null, null, false)
                .id();

        assertThat(trocar.executar(receita, salario).categoria().nome()).isEqualTo("Salário");
    }

    @Test
    void categoriaNulaDeixaSemCategoria() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID despesa = despesaCom(conta, cenario.categoria("Mercado", TipoCategoria.DESPESA));

        LancamentoDto trocado = trocar.executar(despesa, null);

        assertThat(trocado.categoria()).isNull();
        assertThat(guardado(despesa).getCategoriaId()).isNull();
    }

    /** Lançamento incluído no saldo informado: se o caso de uso mexesse no resto, o SALDO_INICIAL mudaria. */
    @Test
    void naoMudaValorDataDescricaoInclusaoNemOSaldo() {
        UUID conta = cenario.conta("Nubank", "4100.00", DIA_10);
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = criar.executar(
                        conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), DIA_10, "Feira", null, true)
                .id();
        Lancamento antes = guardado(despesa);
        BigDecimal saldoInicialAntes = cenario.saldoInicial(conta).getValor();

        trocar.executar(despesa, mercado);
        trocar.executar(despesa, null);
        trocar.executar(despesa, mercado);

        Lancamento depois = guardado(despesa);
        assertThat(depois.getCategoriaId()).isEqualTo(mercado);
        assertThat(depois.getValor()).isEqualByComparingTo(antes.getValor());
        assertThat(depois.getData()).isEqualTo(antes.getData());
        assertThat(depois.getDescricao()).isEqualTo(antes.getDescricao());
        assertThat(depois.isIncluidoNoSaldoInicial()).isTrue();
        assertThat(cenario.saldoInicial(conta).getValor()).isEqualByComparingTo(saldoInicialAntes);
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("4100.00");
    }

    // ---------- 404 ----------

    @Test
    void lancamentoInexistenteE404() {
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> trocar.executar(UUID.randomUUID(), mercado))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void lancamentoDeOutroUsuarioE404ENaoMuda() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Conta da Bia", "100.00");
        UUID despesaDaBia = despesaCom(contaDaBia, null);
        cenario.entrarComo(cenario.ana);
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);

        assertThatThrownBy(() -> trocar.executar(despesaDaBia, mercado))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(guardado(despesaDaBia).getCategoriaId()).isNull();
    }

    @Test
    void categoriaInexistenteE404ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> trocar.executar(despesa, UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(guardado(despesa).getCategoriaId()).isEqualTo(mercado);
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoMuda() {
        cenario.entrarComo(cenario.bia);
        UUID mercadoDaBia = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID despesa = despesaCom(conta, null);

        assertThatThrownBy(() -> trocar.executar(despesa, mercadoDaBia))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(guardado(despesa).getCategoriaId()).isNull();
    }

    // ---------- 422 ----------

    @Test
    void categoriaDeOutroTipoE422ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID salario = cenario.categoria("Salário", TipoCategoria.RECEITA);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> trocar.executar(despesa, salario))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Salário é de receita, e este lançamento é uma despesa.");
        assertThat(guardado(despesa).getCategoriaId()).isEqualTo(mercado);
    }

    @Test
    void categoriaArquivadaQueOLancamentoNaoUsaE422ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID antiga = cenario.categoria("Antiga", TipoCategoria.DESPESA);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(antiga);
        UUID despesa = despesaCom(conta, mercado);

        assertThatThrownBy(() -> trocar.executar(despesa, antiga))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria Antiga está arquivada. Desarquive-a para usar de novo.");
        assertThat(guardado(despesa).getCategoriaId()).isEqualTo(mercado);
    }

    @Test
    void categoriaArquivadaQueOLancamentoJaUsaEMantida() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, mercado);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(mercado);

        assertThat(trocar.executar(despesa, mercado).categoria().nome()).isEqualTo("Mercado");
    }

    @Test
    void transferenciaE422ComCategoriaESemCategoria() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID saida = criarTransferencia
                .executar(nubank, inter, new BigDecimal("30.00"), HOJE, null, false, false)
                .saida()
                .id();

        assertThatThrownBy(() -> trocar.executar(saida, mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Transferência e saldo inicial não têm categoria.");
        assertThatThrownBy(() -> trocar.executar(saida, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Transferência e saldo inicial não têm categoria.");
        assertThat(guardado(saida).getCategoriaId()).isNull();
    }

    @Test
    void saldoInicialE422ComCategoriaESemCategoria() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID saldoInicial = cenario.saldoInicial(conta).getId();

        assertThatThrownBy(() -> trocar.executar(saldoInicial, mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Transferência e saldo inicial não têm categoria.");
        assertThatThrownBy(() -> trocar.executar(saldoInicial, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Transferência e saldo inicial não têm categoria.");
    }

    @Test
    void contaArquivadaE422ENaoMuda() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, null);
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(conta);

        assertThatThrownBy(() -> trocar.executar(despesa, mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A conta está arquivada.");
        assertThatThrownBy(() -> trocar.executar(despesa, null)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(guardado(despesa).getCategoriaId()).isNull();
    }

    @Test
    void despesaAntigaEmContaDeInvestimentoTrocaDeCategoria() {
        UUID conta = cenario.conta("CDB", "1000.00");
        UUID lazer = cenario.categoria("Lazer", TipoCategoria.DESPESA);
        UUID despesa = despesaCom(conta, null);
        cenario.virarInvestimento(conta);

        trocar.executar(despesa, lazer);

        assertThat(guardado(despesa).getCategoriaId()).isEqualTo(lazer);
    }
}
