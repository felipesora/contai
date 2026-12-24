package br.com.contai.application.lancamento.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDoMesDto;
import br.com.contai.application.lancamento.dto.TransferenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LancamentosDoMesUseCaseTest {

    private static final YearMonth DEZEMBRO = YearMonth.from(HOJE);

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
    private final LancamentosDoMesUseCase doMes =
            new LancamentosDoMesUseCase(cenario.lancamentos, cenario.contas, cenario.categorias, cenario.usuarioLogado);

    private UUID despesa(UUID conta, String valor, LocalDate data, String descricao, UUID categoria) {
        return criar.executar(conta, TipoLancamento.DESPESA, new BigDecimal(valor), data, descricao, categoria, false)
                .id();
    }

    private UUID receita(UUID conta, String valor, LocalDate data, String descricao) {
        return criar.executar(conta, TipoLancamento.RECEITA, new BigDecimal(valor), data, descricao, null, false)
                .id();
    }

    @Test
    void transferenciaViraUmItemComOrigemDestinoEValorPositivo() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        TransferenciaDto t =
                criarTransferencia.executar(nubank, inter, new BigDecimal("300.00"), HOJE, "Reserva", false, false);

        List<LancamentoDoMesDto> itens = doMes.executar(DEZEMBRO);

        assertThat(itens).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(t.saida().id());
            assertThat(item.transferenciaId()).isEqualTo(t.transferenciaId());
            assertThat(item.tipo()).isEqualTo(TipoLancamento.TRANSFERENCIA);
            assertThat(item.valor()).isEqualByComparingTo("300.00");
            assertThat(item.data()).isEqualTo(HOJE);
            assertThat(item.descricao()).isEqualTo("Reserva");
            assertThat(item.conta()).isEqualTo(new LancamentoDoMesDto.Conta(nubank, "Nubank", false));
            assertThat(item.contaDestino()).isEqualTo(new LancamentoDoMesDto.Conta(inter, "Inter", false));
            assertThat(item.categoria()).isNull();
            assertThat(item.natureza()).isNull();
            assertThat(item.produtoId()).isNull();
            assertThat(item.incluidoNoSaldoDaConta()).isNull();
        });
    }

    @Test
    void investimentoEResgateTrazemARespostaGravadaNaLinhaDaContaComum() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID cdb = cenario.contaDeInvestimento("CDB", "500.00");
        criarTransferencia.executar(nubank, cdb, new BigDecimal("300.00"), HOJE, "Aplicação", true, false);
        criarTransferencia.executar(cdb, nubank, new BigDecimal("100.00"), HOJE, "Resgate", false, true);
        criarTransferencia.executar(cdb, nubank, new BigDecimal("50.00"), HOJE, "Outro resgate", true, false);

        assertThat(doMes.executar(DEZEMBRO))
                .extracting(LancamentoDoMesDto::descricao, LancamentoDoMesDto::incluidoNoSaldoDaConta)
                .containsExactlyInAnyOrder(
                        tuple("Aplicação", true), tuple("Resgate", true), tuple("Outro resgate", false));
    }

    @Test
    void receitaEDespesaTemValorComSinalESemContaDestino() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID feira = despesa(nubank, "-50.00", HOJE, "Feira", mercado);
        UUID salario = receita(nubank, "4000.00", HOJE, "Salário");

        List<LancamentoDoMesDto> itens = doMes.executar(DEZEMBRO);

        assertThat(itens)
                .extracting(
                        LancamentoDoMesDto::id,
                        LancamentoDoMesDto::tipo,
                        i -> i.valor().toPlainString(),
                        LancamentoDoMesDto::transferenciaId,
                        LancamentoDoMesDto::contaDestino,
                        LancamentoDoMesDto::categoria,
                        LancamentoDoMesDto::produtoId)
                .containsExactly(
                        tuple(salario, TipoLancamento.RECEITA, "4000.00", null, null, null, null),
                        tuple(
                                feira,
                                TipoLancamento.DESPESA,
                                "-50.00",
                                null,
                                null,
                                new CategoriaDoLancamentoDto(mercado, "Mercado"),
                                null));
        assertThat(itens)
                .extracting(LancamentoDoMesDto::conta)
                .containsOnly(new LancamentoDoMesDto.Conta(nubank, "Nubank", false));
    }

    @Test
    void saldoInicialFicaFora() {
        cenario.conta("Nubank", "1000.00");
        cenario.conta("Inter", "-20.00");

        assertThat(doMes.executar(DEZEMBRO)).isEmpty();
    }

    @Test
    void contaECategoriaArquivadasEntram() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID antiga = cenario.conta("Conta antiga", "500.00");
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);
        despesa(antiga, "-25.00", HOJE, "Ração", pets);
        criarTransferencia.executar(nubank, antiga, new BigDecimal("100.00"), HOJE, null, false, false);
        new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas).executar(antiga);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(pets);

        List<LancamentoDoMesDto> itens = doMes.executar(DEZEMBRO);

        assertThat(itens).hasSize(2);
        LancamentoDoMesDto racao = item(itens, TipoLancamento.DESPESA);
        assertThat(racao.conta()).isEqualTo(new LancamentoDoMesDto.Conta(antiga, "Conta antiga", true));
        assertThat(racao.categoria()).isEqualTo(new CategoriaDoLancamentoDto(pets, "Pets"));
        assertThat(item(itens, TipoLancamento.TRANSFERENCIA).contaDestino())
                .isEqualTo(new LancamentoDoMesDto.Conta(antiga, "Conta antiga", true));
    }

    @Test
    void ordemDoMaisNovoParaOMaisAntigoComDesempatePelaCriacao() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        despesa(nubank, "-10.00", LocalDate.of(2026, 12, 3), "Dia 3", null);
        despesa(nubank, "-20.00", HOJE, "Hoje, primeiro", null);
        receita(inter, "30.00", LocalDate.of(2026, 12, 8), "Dia 8");
        criarTransferencia.executar(nubank, inter, new BigDecimal("40.00"), HOJE, "Hoje, segundo", false, false);
        despesa(inter, "-50.00", HOJE, "Hoje, terceiro", null);

        List<LancamentoDoMesDto> itens = doMes.executar(DEZEMBRO);

        assertThat(itens)
                .extracting(LancamentoDoMesDto::descricao)
                .containsExactly("Hoje, terceiro", "Hoje, segundo", "Hoje, primeiro", "Dia 8", "Dia 3");
    }

    @Test
    void trazSoOMesPedidoDeTodasAsContas() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        despesa(nubank, "-10.00", HOJE, "Dezembro, Nubank", null);
        despesa(inter, "-20.00", HOJE, "Dezembro, Inter", null);
        despesa(nubank, "-90.00", LocalDate.of(2026, 11, 30), "Novembro", null);

        assertThat(doMes.executar(DEZEMBRO))
                .extracting(LancamentoDoMesDto::descricao)
                .containsExactly("Dezembro, Inter", "Dezembro, Nubank");
        assertThat(doMes.executar(DEZEMBRO.minusMonths(1)))
                .extracting(LancamentoDoMesDto::descricao)
                .containsExactly("Novembro");
    }

    @Test
    void naoTrazNadaDeOutroUsuario() {
        cenario.entrarComo(cenario.bia);
        UUID contaDaBia = cenario.conta("Conta da Bia", "100.00");
        UUID outraDaBia = cenario.conta("Outra da Bia", "0.00");
        despesa(contaDaBia, "-10.00", HOJE, "Da Bia", cenario.categoria("Pets", TipoCategoria.DESPESA));
        criarTransferencia.executar(contaDaBia, outraDaBia, new BigDecimal("5.00"), HOJE, null, false, false);
        cenario.entrarComo(cenario.ana);
        UUID daAna = cenario.conta("Da Ana", "100.00");
        despesa(daAna, "-1.00", HOJE, "Da Ana", null);

        assertThat(doMes.executar(DEZEMBRO))
                .extracting(LancamentoDoMesDto::descricao)
                .containsExactly("Da Ana");
    }

    // ---------- investimento ----------

    @Test
    void aplicacaoDeContaComumEmInvestimentoEInvestimento() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID tesouro = cenario.contaDeInvestimento("Tesouro", "0.00");
        criarTransferencia.executar(nubank, tesouro, new BigDecimal("500.00"), HOJE, null, false, false);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(NaturezaDaTransferencia.INVESTIMENTO, tesouro);
    }

    @Test
    void resgateEDeInvestimentoParaContaComum() {
        UUID nubank = cenario.conta("Nubank", "0.00");
        UUID tesouro = cenario.contaDeInvestimento("Tesouro", "1000.00");
        criarTransferencia.executar(tesouro, nubank, new BigDecimal("500.00"), HOJE, null, false, false);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(NaturezaDaTransferencia.RESGATE, tesouro);
    }

    @Test
    void entreDoisProdutosNaoHaNaturezaEOProdutoEODestino() {
        UUID tesouro = cenario.contaDeInvestimento("Tesouro", "1000.00");
        UUID cdb = cenario.contaDeInvestimento("CDB", "0.00");
        criarTransferencia.executar(tesouro, cdb, new BigDecimal("500.00"), HOJE, null, false, false);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(null, cdb);
    }

    @Test
    void entreDuasContasComunsNaoHaNaturezaNemProduto() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        UUID inter = cenario.conta("Inter", "0.00");
        criarTransferencia.executar(nubank, inter, new BigDecimal("500.00"), HOJE, null, false, false);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(null, null);
    }

    @Test
    void aNaturezaVemTambemComContaEProdutoArquivados() {
        UUID nubank = cenario.conta("Nubank", "0.00");
        UUID tesouro = cenario.contaDeInvestimento("Tesouro", "1000.00");
        criarTransferencia.executar(tesouro, nubank, new BigDecimal("500.00"), HOJE, null, false, false);
        ArquivarContaUseCase arquivar = new ArquivarContaUseCase(cenario.contasDoUsuario, cenario.contas);
        arquivar.executar(nubank);
        arquivar.executar(tesouro);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(NaturezaDaTransferencia.RESGATE, tesouro);
    }

    /** De antes da ADR 0030. Sem o produtoId, a tela ofereceria editar, e a API recusa. */
    @Test
    void despesaAntigaDeProdutoTrazOProdutoSemNatureza() {
        UUID nubank = cenario.conta("Nubank", "1000.00");
        despesa(nubank, "-10.00", HOJE, "Taxa", null);
        cenario.virarInvestimento(nubank);

        assertThat(doMes.executar(DEZEMBRO))
                .singleElement()
                .extracting(LancamentoDoMesDto::natureza, LancamentoDoMesDto::produtoId)
                .containsExactly(null, nubank);
    }

    private static LancamentoDoMesDto item(List<LancamentoDoMesDto> itens, TipoLancamento tipo) {
        return itens.stream().filter(i -> i.tipo() == tipo).findFirst().orElseThrow();
    }
}
