package br.com.contai.application.recorrencia.usecase;

import static br.com.contai.application.support.CenarioContas.AMANHA;
import static br.com.contai.application.support.CenarioContas.DIA_10;
import static br.com.contai.application.support.CenarioContas.HOJE;
import static br.com.contai.application.support.CenarioContas.MES_ATUAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.application.recorrencia.dto.RecorrenciaDto;
import br.com.contai.application.support.CenarioContas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.model.SituacaoPrevisto;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Hoje é 14/12/2026. O cartão fecha no dia 5 e vence no dia 10: a compra de hoje é da fatura de janeiro. A Netflix cai
 * no dia 12, então a de dezembro está atrasada.
 */
class RecorrenciaNoCartaoUseCasesTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final BigDecimal QUARENTA = new BigDecimal("-40.00");
    private static final RegraDeData DIA_12 = RegraDeData.diaFixo(12);

    private final CenarioContas cenario = new CenarioContas();
    private final CriarRecorrenciaUseCase criar = new CriarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.clock);
    private final EditarRecorrenciaUseCase editar = new EditarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias);
    private final ListarRecorrenciasUseCase listar = new ListarRecorrenciasUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.recorrencias,
            cenario.contas,
            cenario.cartoes,
            cenario.categorias,
            cenario.usuarioLogado);
    private final EncerrarRecorrenciaUseCase encerrar = new EncerrarRecorrenciaUseCase(
            cenario.recorrenciasDoUsuario,
            cenario.destinosDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.recorrencias,
            cenario.ocorrencias);
    private final ExcluirRecorrenciaUseCase excluir =
            new ExcluirRecorrenciaUseCase(cenario.recorrenciasDoUsuario, cenario.recorrencias, cenario.ocorrencias);
    private final PularPrevistoUseCase pular =
            new PularPrevistoUseCase(cenario.ocorrenciasDoUsuario, cenario.ocorrencias);
    private final PrevistosDoMesUseCase previstos = new PrevistosDoMesUseCase(
            cenario.recorrencias,
            cenario.ocorrencias,
            cenario.lancamentos,
            cenario.compras,
            cenario.contas,
            cenario.cartoes,
            cenario.faturas,
            cenario.categorias,
            cenario.usuarioLogado,
            cenario.calendario);
    private final ConfirmarPrevistoNoCartaoUseCase confirmar = new ConfirmarPrevistoNoCartaoUseCase(
            cenario.ocorrenciasDoUsuario,
            cenario.cartoesDoUsuario,
            cenario.comprasDoUsuario,
            cenario.categoriasDoUsuario,
            cenario.compras,
            cenario.ocorrencias,
            cenario.calendario,
            cenario.clock);

    private UUID conta;
    private UUID cartao;
    private UUID streaming;
    private UUID netflix;

    @BeforeEach
    void criarNetflix() {
        conta = cenario.conta("Inter", "100.00");
        cartao = cenario.cartao("Nubank", conta);
        streaming = cenario.categoria("Streaming", TipoCategoria.DESPESA);
        netflix = criar(null, cartao, streaming).id();
    }

    private RecorrenciaDto criar(UUID contaId, UUID cartaoId, UUID categoriaId) {
        return criar.executar(
                "Netflix",
                TipoMovimento.DESPESA,
                QUARENTA,
                contaId,
                cartaoId,
                categoriaId,
                Frequencia.MENSAL,
                null,
                DIA_12,
                MES_ATUAL,
                null);
    }

    private RecorrenciaDto editar(UUID contaId, UUID cartaoId) {
        return editar.executar(netflix, "Netflix", QUARENTA, contaId, cartaoId, streaming, DIA_12);
    }

    private CompraDto confirmar(YearMonth mes, LocalDate data) {
        return confirmar.executar(netflix, mes, QUARENTA, data, cartao);
    }

    private static void recusa(String mensagem, Executable acao) {
        assertThatThrownBy(acao::execute)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }

    private void arquivarCartao() {
        Cartao guardado = cenario.cartoes.guardado(cartao).orElseThrow();
        guardado.arquivar();
        cenario.cartoes.salvar(guardado);
    }

    private boolean semCompras() {
        return cenario.compras.listarPorCartao(cartao, cenario.ana).isEmpty();
    }

    // ---------- cadastro ----------

    @Test
    void criaNoCartaoComAContaNula() {
        RecorrenciaDto dto = criar(null, cartao, streaming);

        assertThat(dto.conta()).isNull();
        assertThat(dto.cartao()).isEqualTo(new RecorrenciaDto.Cartao(cartao, "Nubank", false));
        Recorrencia guardada = cenario.recorrencias.guardada(dto.id()).orElseThrow();
        assertThat(guardada.getContaId()).isNull();
        assertThat(guardada.getCartaoId()).isEqualTo(cartao);
    }

    @Test
    void recusaOsDoisOuNenhum() {
        String semDestino = "Informe a conta ou o cartão da recorrência.";
        String comOsDois = "A recorrência cai em uma conta ou em um cartão, e não nos dois.";

        recusa(semDestino, () -> criar(null, null, null));
        recusa(comOsDois, () -> criar(conta, cartao, null));
        recusa(semDestino, () -> editar(null, null));
        recusa(comOsDois, () -> editar(conta, cartao));
    }

    @Test
    void recusaReceitaNoCartao() {
        Executable receita = () -> criar.executar(
                "Cashback",
                TipoMovimento.RECEITA,
                new BigDecimal("10.00"),
                null,
                cartao,
                null,
                Frequencia.MENSAL,
                null,
                DIA_12,
                MES_ATUAL,
                null);

        recusa("No cartão, a recorrência é sempre uma despesa.", receita);
    }

    @Test
    void recusaCartaoArquivadoNaCriacaoMasMantemOQueJaEstavaEmUso() {
        arquivarCartao();

        recusa("O cartão Nubank está arquivado. Desarquive-o para usar de novo.", () -> criar(null, cartao, null));
        assertThat(editar(null, cartao).cartao().arquivado()).isTrue();
    }

    @Test
    void editarTrocaOCartaoPelaContaEOContrario() {
        RecorrenciaDto naConta = editar(conta, null);
        assertThat(naConta.conta().id()).isEqualTo(conta);
        assertThat(naConta.cartao()).isNull();

        RecorrenciaDto noCartao = editar(null, cartao);
        assertThat(noCartao.conta()).isNull();
        assertThat(noCartao.cartao().id()).isEqualTo(cartao);
    }

    @Test
    void listaJuntaAsDeContaEAsDeCartao() {
        criar(conta, null, null);

        var lista = listar.executar(false);

        assertThat(lista).hasSize(2);
        assertThat(lista.stream()
                        .filter(r -> r.cartao() != null)
                        .map(RecorrenciaDto::id)
                        .toList())
                .containsExactly(netflix);
        assertThat(lista.stream().filter(r -> r.conta() != null).toList()).hasSize(1);
    }

    @Test
    void cartaoDeOutroUsuarioE404() {
        cenario.entrarComo(cenario.bia);
        UUID cartaoDaBia = cenario.cartao("Da Bia", cenario.conta("Conta da Bia", "0.00"));
        cenario.entrarComo(cenario.ana);

        assertThatThrownBy(() -> criar(null, cartaoDaBia, null)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> editar(null, cartaoDaBia)).isInstanceOf(RecursoNaoEncontradoException.class);
        assertThatThrownBy(() -> confirmar.executar(netflix, MES_ATUAL, QUARENTA, HOJE, cartaoDaBia))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- previstos ----------

    @Test
    void previstoTrazOCartaoEAFaturaEmQueCairia() {
        PrevistoDto atrasado = previstos.executar(JANEIRO).atrasados().getFirst();
        PrevistoDto deJaneiro = previstos.executar(JANEIRO).doMes().getFirst();

        assertThat(atrasado.conta()).isNull();
        assertThat(atrasado.cartao().id()).isEqualTo(cartao);
        assertThat(atrasado.compraId()).isNull();
        assertThat(atrasado.faturaPrevista()).isEqualTo(JANEIRO);
        assertThat(deJaneiro.faturaPrevista()).isEqualTo(YearMonth.of(2027, 2));
    }

    @Test
    void previstoDeContaNaoTemFatura() {
        editar(conta, null);

        PrevistoDto previsto = previstos.executar(JANEIRO).doMes().getFirst();

        assertThat(previsto.cartao()).isNull();
        assertThat(previsto.faturaPrevista()).isNull();
    }

    @Test
    void confirmadoApareceNoMesDaCompraComOsDadosDela() {
        CompraDto compra = confirmar.executar(netflix, JANEIRO, new BigDecimal("-55.90"), HOJE, cartao);

        PrevistoDto confirmado = previstos.executar(MES_ATUAL).doMes().stream()
                .filter(p -> p.situacao() == SituacaoPrevisto.CONFIRMADO)
                .findFirst()
                .orElseThrow();
        assertThat(confirmado.mesReferencia()).isEqualTo(JANEIRO);
        assertThat(confirmado.data()).isEqualTo(HOJE);
        assertThat(confirmado.valor()).isEqualByComparingTo("-55.90");
        assertThat(confirmado.cartao().id()).isEqualTo(cartao);
        assertThat(confirmado.compraId()).isEqualTo(compra.id());
        assertThat(confirmado.lancamentoId()).isNull();
        assertThat(confirmado.faturaPrevista()).isEqualTo(JANEIRO);
        assertThat(previstos.executar(JANEIRO).doMes()).isEmpty();
    }

    // ---------- confirmar ----------

    @Test
    void confirmarCriaACompraNaFaturaDaDataENaoMudaOSaldo() {
        CompraDto dto = confirmar(MES_ATUAL, HOJE);

        Compra compra = cenario.compras.guardada(dto.id()).orElseThrow();
        assertThat(compra.getTipo()).isEqualTo(TipoCompra.COMPRA);
        assertThat(compra.getParcelas()).isEqualTo(1);
        assertThat(compra.getDescricao()).isEqualTo("Netflix");
        assertThat(compra.getCategoriaId()).isEqualTo(streaming);
        assertThat(compra.getPrimeiraFatura()).isEqualTo(JANEIRO);
        assertThat(compra.isFaturaEscolhida()).isFalse();
        assertThat(cenario.saldo(conta)).isEqualByComparingTo("100.00");
    }

    @Test
    void corrigirValorDataECartaoNaoMudaOCadastro() {
        UUID outro = cenario.cartao("Inter", conta);

        CompraDto dto = confirmar.executar(netflix, MES_ATUAL, new BigDecimal("-55.90"), DIA_10, outro);

        assertThat(dto.cartaoId()).isEqualTo(outro);
        assertThat(dto.valor()).isEqualByComparingTo("-55.90");
        assertThat(dto.data()).isEqualTo(DIA_10);
        Recorrencia cadastro = cenario.recorrencias.guardada(netflix).orElseThrow();
        assertThat(cadastro.getCartaoId()).isEqualTo(cartao);
        assertThat(cadastro.getValor()).isEqualByComparingTo("-40.00");
    }

    @Test
    void confirmarComACategoriaArquivadaDepoisDoCadastro() {
        Categoria guardada = cenario.categorias.guardada(streaming).orElseThrow();
        guardada.arquivar();
        cenario.categorias.salvar(guardada);

        assertThat(confirmar(MES_ATUAL, HOJE).categoria().id()).isEqualTo(streaming);
    }

    @Test
    void confirmarDuasVezesCriaUmaCompraSo() {
        confirmar(MES_ATUAL, HOJE);

        recusa("Este mês já foi confirmado.", () -> confirmar(MES_ATUAL, HOJE));
        assertThat(cenario.compras.listarPorCartao(cartao, cenario.ana)).hasSize(1);
    }

    @Test
    void naoConfirmaMesPulado() {
        pular.executar(netflix, MES_ATUAL);

        recusa("Este mês foi pulado. Desfaça o pulo para confirmar.", () -> confirmar(MES_ATUAL, HOJE));
        assertThat(semCompras()).isTrue();
    }

    @Test
    void naoConfirmaEmCartaoArquivadoNemNoFuturo() {
        assertThatThrownBy(() -> confirmar(MES_ATUAL, AMANHA)).isInstanceOf(RegraDeNegocioException.class);
        arquivarCartao();
        assertThatThrownBy(() -> confirmar(MES_ATUAL, HOJE)).isInstanceOf(RegraDeNegocioException.class);

        assertThat(semCompras()).isTrue();
    }

    @Test
    void naoConfirmaEmFaturaPagaEOMesContinuaPendente() {
        cenario.pagarFatura(cartao, JANEIRO);

        recusa(
                "A fatura de 01/2027 já foi paga, e as compras dela não mudam. Para corrigir, lance um estorno.",
                () -> confirmar(MES_ATUAL, HOJE));
        assertThat(semCompras()).isTrue();
        assertThat(previstos.executar(MES_ATUAL).atrasados()).hasSize(1);
    }

    @Test
    void naoConfirmaReceitaNoCartao() {
        UUID salario = criar.executar(
                        "Salário",
                        TipoMovimento.RECEITA,
                        new BigDecimal("4000.00"),
                        conta,
                        null,
                        null,
                        Frequencia.MENSAL,
                        null,
                        DIA_12,
                        MES_ATUAL,
                        null)
                .id();

        recusa(
                "No cartão, a recorrência é sempre uma despesa.",
                () -> confirmar.executar(salario, MES_ATUAL, new BigDecimal("4000.00"), HOJE, cartao));
    }

    // ---------- encerrar e excluir ----------

    @Test
    void naoEncerraAntesDoMesConfirmadoNoCartao() {
        confirmar(JANEIRO, HOJE);

        assertThatThrownBy(() -> encerrar.executar(netflix, MES_ATUAL)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(encerrar.executar(netflix, JANEIRO).cartao().id()).isEqualTo(cartao);
    }

    @Test
    void naoExcluiComMesConfirmadoNoCartao() {
        confirmar(MES_ATUAL, HOJE);

        assertThatThrownBy(() -> excluir.executar(netflix)).isInstanceOf(RegraDeNegocioException.class);
        assertThat(cenario.recorrencias.guardada(netflix)).isPresent();
    }

    // ---------- datas ----------

    @Test
    void dia15DeAgostoDe2027CaiNoDomingoNoCartaoENaSegundaNaConta() {
        YearMonth agosto = YearMonth.of(2027, 8);
        RegraDeData dia15 = RegraDeData.diaFixo(15);

        editar.executar(netflix, "Netflix", QUARENTA, null, cartao, streaming, dia15);
        assertThat(cenario.recorrencias.guardada(netflix).orElseThrow().dataPelaRegra(agosto))
                .isEqualTo(LocalDate.of(2027, 8, 15));

        editar.executar(netflix, "Netflix", QUARENTA, conta, null, streaming, dia15);
        assertThat(cenario.recorrencias.guardada(netflix).orElseThrow().dataPelaRegra(agosto))
                .isEqualTo(LocalDate.of(2027, 8, 16));
    }
}
