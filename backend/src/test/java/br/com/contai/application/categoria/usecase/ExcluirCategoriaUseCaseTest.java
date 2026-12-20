package br.com.contai.application.categoria.usecase;

import static br.com.contai.application.support.CenarioContas.HOJE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.lancamento.usecase.CriarLancamentoUseCase;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.CompraDeTeste;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExcluirCategoriaUseCaseTest {

    private final CenarioContas cenario = new CenarioContas();
    private final ExcluirCategoriaUseCase excluir = new ExcluirCategoriaUseCase(
            cenario.categoriasDoUsuario,
            cenario.categorias,
            cenario.lancamentos,
            cenario.recorrencias,
            cenario.compras);
    private final CriarLancamentoUseCase lancar = new CriarLancamentoUseCase(
            cenario.contasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.lancamentos,
            cenario.recalculador,
            cenario.calendario,
            cenario.clock);

    @Test
    void semLancamentosExclui() {
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        excluir.executar(pets);

        assertThat(cenario.categorias.guardada(pets)).isEmpty();
    }

    @Test
    void comLancamentosE422SugerindoArquivarENaoExclui() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, mercado, false);

        assertThatThrownBy(() -> excluir.executar(mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria tem lançamentos. Arquive-a para tirar das opções.");
        assertThat(cenario.categorias.guardada(mercado)).isPresent();
    }

    @Test
    void lancamentoSemCategoriaNaoImpedeExcluir() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        lancar.executar(conta, TipoLancamento.DESPESA, new BigDecimal("-50.00"), HOJE, null, null, false);
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        excluir.executar(pets);

        assertThat(cenario.categorias.guardada(pets)).isEmpty();
    }

    @Test
    void categoriaDeOutroUsuarioE404ENaoExclui() {
        cenario.entrarComo(cenario.bia);
        UUID daBia = cenario.categoria("Pets", TipoCategoria.DESPESA);
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> excluir.executar(daBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThat(cenario.categorias.guardada(daBia)).isPresent();
    }

    @Test
    void categoriaUsadaPorRecorrenciaE422SugerindoArquivar() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        UUID moradia = cenario.categoria("Moradia", TipoCategoria.DESPESA);
        recorrenciaUsando(conta, moradia, null);

        assertThatThrownBy(() -> excluir.executar(moradia))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria é usada por uma recorrência. Arquive-a para tirar das opções.");
        assertThat(cenario.categorias.guardada(moradia)).isPresent();
    }

    @Test
    void recorrenciaSemCategoriaNaoImpedeExcluir() {
        UUID conta = cenario.conta("Nubank", "1000.00");
        recorrenciaUsando(conta, null, null);
        UUID pets = cenario.categoria("Pets", TipoCategoria.DESPESA);

        excluir.executar(pets);

        assertThat(cenario.categorias.guardada(pets)).isEmpty();
    }

    @Test
    void categoriaUsadaPorCompraNoCartaoE422SugerindoArquivar() {
        UUID mercado = cenario.categoria("Mercado", TipoCategoria.DESPESA);
        UUID cartaoId = cenario.cartao("Nubank", cenario.conta("Nubank", "1000.00"));
        Cartao cartao = cenario.cartoes.guardado(cartaoId).orElseThrow();
        BigDecimal valor = new BigDecimal("-10.00");
        YearMonth janeiro = YearMonth.of(2027, 1);
        Compra compra = CompraDeTeste.criar(cartao, TipoCompra.COMPRA, valor, 1, HOJE, janeiro);
        compra.trocarCategoria(cenario.categorias.guardada(mercado).orElseThrow());
        cenario.compras.salvar(compra);

        assertThatThrownBy(() -> excluir.executar(mercado))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A categoria é usada por uma compra no cartão. Arquive-a para tirar das opções.");
        assertThat(cenario.categorias.guardada(mercado)).isPresent();
    }

    /** Recorrência da Ana guardada direto no repositório, ativa ou encerrada: as duas impedem a exclusão. */
    private void recorrenciaUsando(UUID contaId, UUID categoriaId, YearMonth fim) {
        cenario.recorrencias.salvar(Recorrencia.reconstituir(
                UUID.randomUUID(),
                cenario.ana,
                contaId,
                null,
                categoriaId,
                "Aluguel",
                TipoMovimento.DESPESA,
                new BigDecimal("-1500.00"),
                Frequencia.MENSAL,
                null,
                RegraDeData.diaFixo(10),
                YearMonth.of(2026, 1),
                fim,
                Instant.parse("2026-01-01T12:00:00Z")));
    }
}
