package br.com.contai.application.fatura.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.usecase.ArquivarCategoriaUseCase;
import br.com.contai.application.fatura.dto.ParceladasDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A lista das parceladas (issue #271). Hoje é 14/12/2026, e a fatura aberta do cartão é a de 01/2027. */
class ListarParceladasUseCaseTest {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth MARCO = YearMonth.of(2027, 3);

    private final CenarioContas cenario = new CenarioContas();
    private final UUID pessoais = cenario.categoria("Compras pessoais", TipoCategoria.DESPESA);
    private final UUID cartao = cartaoDesdeNovembro();

    private final ListarParceladasUseCase listar = new ListarParceladasUseCase(
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.compras,
            cenario.categorias,
            cenario.calendario);

    @Test
    void exemploDaIssue() {
        UUID violao = compra("Violão", "-600.00", 3, JANEIRO, HOJE, pessoais);
        UUID fone = compra("Fone", "-150.00", 3, NOVEMBRO, HOJE, null);
        compra("Tênis", "-180.00", 2, NOVEMBRO, HOJE, null);
        compra("Mercado", "-50.00", 1, JANEIRO, HOJE, null);
        cenario.pagarFatura(cartao, NOVEMBRO);
        cenario.pagarFatura(cartao, DEZEMBRO);

        ParceladasDto parceladas = listar.executar(cartao);

        assertThat(parceladas.totalRestante()).isEqualTo(new BigDecimal("-650.00"));
        assertThat(parceladas.compras())
                .containsExactly(
                        new ParceladasDto.Item(
                                fone,
                                "Fone",
                                HOJE,
                                null,
                                new BigDecimal("-150.00"),
                                3,
                                0,
                                1,
                                new BigDecimal("-50.00"),
                                JANEIRO,
                                new BigDecimal("-50.00"),
                                JANEIRO),
                        new ParceladasDto.Item(
                                violao,
                                "Violão",
                                HOJE,
                                new ParceladasDto.Categoria(pessoais, "Compras pessoais"),
                                new BigDecimal("-600.00"),
                                3,
                                0,
                                3,
                                new BigDecimal("-600.00"),
                                JANEIRO,
                                new BigDecimal("-200.00"),
                                MARCO));
    }

    @Test
    void noEmpateAMaisNovaVemPrimeiro() {
        compra("Antiga", "-90.00", 3, JANEIRO, HOJE.minusDays(2), null);
        compra("Nova", "-90.00", 3, JANEIRO, HOJE, null);
        compra("Do meio", "-90.00", 3, JANEIRO, HOJE.minusDays(1), null);
        compra("Termina antes", "-90.00", 2, JANEIRO, HOJE.minusDays(9), null);

        assertThat(listar.executar(cartao).compras())
                .extracting(ParceladasDto.Item::descricao)
                .containsExactly("Termina antes", "Nova", "Do meio", "Antiga");
    }

    @Test
    void categoriaArquivadaContinuaComONome() {
        compra("Violão", "-600.00", 3, JANEIRO, HOJE, pessoais);
        new ArquivarCategoriaUseCase(cenario.categoriasDoUsuario, cenario.categorias).executar(pessoais);

        assertThat(listar.executar(cartao).compras().getFirst().categoria())
                .isEqualTo(new ParceladasDto.Categoria(pessoais, "Compras pessoais"));
    }

    @Test
    void cartaoSemComprasTemListaVaziaETotalZeroComDuasCasas() {
        ParceladasDto parceladas = listar.executar(cartao);

        assertThat(parceladas.compras()).isEmpty();
        assertThat(parceladas.totalRestante()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void cartaoArquivadoResponde() {
        compra("Violão", "-600.00", 3, JANEIRO, HOJE, null);
        Cartao arquivado = cenario.cartoes.guardado(cartao).orElseThrow();
        arquivado.arquivar();
        cenario.cartoes.salvar(arquivado);

        assertThat(listar.executar(cartao).compras()).hasSize(1);
    }

    @Test
    void cartaoDeOutroUsuarioNaoEhEncontrado() {
        cenario.entrarComo(cenario.bia);

        assertThatThrownBy(() -> listar.executar(cartao)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- auxiliares ----------

    private UUID cartaoDesdeNovembro() {
        UUID id = UUID.randomUUID();
        UUID conta = cenario.conta("Inter", "1000.00");
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        cenario.cartoes.salvar(Cartao.reconstituir(
                id, cenario.ana, "Nubank", conta, null, regras, NOVEMBRO, false, CenarioContas.AGORA));
        return id;
    }

    private UUID compra(
            String descricao, String valor, int parcelas, YearMonth fatura, LocalDate data, UUID categoria) {
        UUID id = UUID.randomUUID();
        Instant criadoEm = CenarioContas.AGORA;
        cenario.compras.salvar(Compra.reconstituir(
                id,
                cenario.ana,
                cartao,
                TipoCompra.COMPRA,
                new BigDecimal(valor),
                parcelas,
                0,
                data,
                descricao,
                categoria,
                fatura,
                true,
                criadoEm));
        return id;
    }
}
