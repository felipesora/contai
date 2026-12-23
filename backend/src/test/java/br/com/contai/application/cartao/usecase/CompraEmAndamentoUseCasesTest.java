package br.com.contai.application.cartao.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.cartao.dto.ParceladaDoCadastro;
import br.com.contai.application.fatura.dto.ParceladasDto;
import br.com.contai.application.fatura.usecase.ListarParceladasUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.ParceladaInformada;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Hoje é 14/12/2026 e o cartão fecha 5 e vence 10: a fatura atual é a de 01/2027. */
class CompraEmAndamentoUseCasesTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID conta = cenario.conta("Nubank conta", "100.00");
    private final UUID cartao = cenario.cartao("Nubank", conta);

    private final CriarCompraEmAndamentoUseCase criar = new CriarCompraEmAndamentoUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.calendario,
            cenario.clock);
    private final CriarCartaoUseCase criarCartao = new CriarCartaoUseCase(
            cenario.contasDoUsuario, cenario.cartoes, cenario.compras, cenario.calendario, cenario.clock);
    private final EditarCompraUseCase editar = new EditarCompraUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.calendario);
    private final ListarParceladasUseCase listar = new ListarParceladasUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.compras,
            cenario.categorias,
            cenario.calendario);

    // ---------- a mesma conta nas duas entradas ----------

    @ParameterizedTest(name = "{0} em {1}x, {2} pagas, incluída {3}: {4} em {5}x, anteriores {6}, desde {7}")
    @CsvSource({
        " -600.00,  3, 0, false, -600.00, 3, 0, 2027-01",
        " -600.00,  3, 0, true,  -400.00, 2, 1, 2027-02",
        "-1000.00, 10, 5, true,  -400.00, 4, 6, 2027-02",
        "-1000.00, 10, 5, false, -500.00, 5, 5, 2027-01",
        " -100.00,  3, 1, false,  -66.66, 2, 1, 2027-01",
        " -300.00,  3, 2, false, -100.00, 1, 2, 2027-01"
    })
    void exemplosDaIssueNasDuasEntradas(
            BigDecimal total,
            int vezes,
            int pagas,
            boolean incluida,
            BigDecimal valor,
            int parcelas,
            int anteriores,
            YearMonth primeira) {
        ParceladaInformada informada = new ParceladaInformada(total, vezes, pagas, incluida, JANEIRO);

        UUID avulsa = criar.executar(cartao, informada, "Violão", null).id();
        UUID outroCartao = cadastrarCartaoCom(informada);

        Compra doCadastro =
                cenario.compras.listarPorCartao(outroCartao, cenario.ana).getFirst();
        for (Compra compra : List.of(guardada(avulsa), doCadastro)) {
            assertThat(compra.getValor()).isEqualTo(valor);
            assertThat(compra.getParcelas()).isEqualTo(parcelas);
            assertThat(compra.getParcelasAnteriores()).isEqualTo(anteriores);
            assertThat(compra.getPrimeiraFatura()).isEqualTo(primeira);
            assertThat(compra.getDescricao()).isEqualTo("Violão");
            assertThat(compra.getData()).isEqualTo(HOJE);
            assertThat(compra.isFaturaEscolhida()).isTrue();
        }
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    @Test
    void semNadaAFaltarNenhumaDasDuasCria() {
        ParceladaInformada quitada = new ParceladaInformada(new BigDecimal("-300.00"), 3, 2, true, JANEIRO);
        String mensagem = "Não falta nenhuma parcela: a última já está na fatura de 01/2027.";

        recusa(mensagem, () -> criar.executar(cartao, quitada, null, null));
        recusa(mensagem, () -> cadastrarCartaoCom(quitada));
        assertThat(cenario.compras.listarPorCartao(cartao, cenario.ana)).isEmpty();
        assertThat(cenario.cartoes.listarAtivos(cenario.ana)).hasSize(1);
    }

    // ---------- na tela avulsa ----------

    @Test
    void guardaACategoria() {
        UUID casa = cenario.categoria("Casa", TipoCategoria.DESPESA);

        CompraDto compra = criar.executar(cartao, geladeira(true), "Geladeira", casa);

        assertThat(compra.categoria()).isEqualTo(new CompraDto.Categoria(casa, "Casa"));
        assertThat(compra.parcelasAnteriores()).isEqualTo(6);
    }

    @Test
    void comAFaturaAtualPagaSoAceitaAPartirDaProxima() {
        cenario.pagarFatura(cartao, JANEIRO);

        assertThatThrownBy(() -> criar.executar(cartao, geladeira(false), null, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("A fatura de 01/2027 já foi paga");
        assertThat(criar.executar(cartao, geladeira(true), null, null).primeiraFatura())
                .isEqualTo(FEVEREIRO);
    }

    @Test
    void aFaturaAtualSegueOFechamentoAjustado() {
        Cartao guardado = cenario.cartoes.guardado(cartao).orElseThrow();
        // Fechando em 14/12, hoje, a de janeiro já não recebe as compras
        AjusteDeDatas ajuste = new AjusteDeDatas(HOJE, null);
        cenario.faturas.salvar(
                FaturaGravada.nova(guardado, JANEIRO, cenario.clock).comAjuste(ajuste));

        String mudou = "A fatura atual agora é a de 02/2027. Confira de novo quantas parcelas você já pagou.";
        recusa(mudou, () -> criar.executar(cartao, geladeira(false), null, null));
        ParceladaInformada deFevereiro = new ParceladaInformada(new BigDecimal("-1000.00"), 10, 5, false, FEVEREIRO);
        assertThat(criar.executar(cartao, deFevereiro, null, null).primeiraFatura())
                .isEqualTo(FEVEREIRO);
    }

    @Test
    void recusaCartaoArquivadoEDeOutroUsuario() {
        Cartao arquivado = cenario.cartoes.guardado(cartao).orElseThrow();
        arquivado.arquivar();
        cenario.cartoes.salvar(arquivado);
        assertThatThrownBy(() -> criar.executar(cartao, geladeira(false), null, null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("arquivado");

        cenario.entrarComo(cenario.bia);
        assertThatThrownBy(() -> criar.executar(cartao, geladeira(false), null, null))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- depois de criada ----------

    @Test
    void comUmaSoParcelaFaltandoApareceEntreAsParceladasESaiQuandoPaga() {
        ParceladaInformada curso = new ParceladaInformada(new BigDecimal("-300.00"), 3, 2, false, JANEIRO);
        criar.executar(cartao, curso, "Curso", null);

        ParceladasDto.Item item = listar.executar(cartao).compras().getFirst();
        assertThat(item.parcelas()).isEqualTo(1);
        assertThat(item.parcelasAnteriores()).isEqualTo(2);
        assertThat(item.parcelasRestantes()).isEqualTo(1);

        cenario.pagarFatura(cartao, JANEIRO);
        assertThat(listar.executar(cartao).compras()).isEmpty();
    }

    @Test
    void editarNaoPerdeAsAnterioresNemPassaDe48() {
        UUID compra = criar.executar(cartao, geladeira(true), "Geladeira", null).id();

        assertThat(editar(compra, 42).parcelasAnteriores()).isEqualTo(6);
        assertThat(guardada(compra).getParcelas()).isEqualTo(42);
        recusa("Contando as 6 anteriores, a compra pode ter no máximo 48 parcelas.", () -> editar(compra, 43));
        assertThat(guardada(compra).getParcelas()).isEqualTo(42);
    }

    // ---------- auxiliares ----------

    /** R$ 1.000,00 em 10, com 5 pagas. */
    private static ParceladaInformada geladeira(boolean incluida) {
        return new ParceladaInformada(new BigDecimal("-1000.00"), 10, 5, incluida, JANEIRO);
    }

    private CompraDto editar(UUID compra, int parcelas) {
        LocalDate data = HOJE.minusDays(1);
        return editar.executar(compra, new BigDecimal("-500.00"), parcelas, data, "Outra", null, FEVEREIRO);
    }

    private UUID cadastrarCartaoCom(ParceladaInformada informada) {
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        List<ParceladaDoCadastro> parceladas = List.of(new ParceladaDoCadastro("Violão", informada));
        return criarCartao
                .executar("Inter", regras, conta, null, List.of(), parceladas, List.of())
                .id();
    }

    private Compra guardada(UUID id) {
        return cenario.compras.guardada(id).orElseThrow();
    }

    private static void recusa(String mensagem, Runnable comando) {
        assertThatThrownBy(comando::run)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }
}
