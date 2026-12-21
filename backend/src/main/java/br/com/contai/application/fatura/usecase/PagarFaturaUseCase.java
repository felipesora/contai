package br.com.contai.application.fatura.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * É aqui que o dinheiro do cartão sai da conta (ADR 0027). Vale também para cartão arquivado: excluir um pagamento
 * antigo reabre a fatura, e a pessoa precisa poder pagá-la de novo. Para desfazer, basta excluir o lançamento.
 */
@Service
@Transactional
public class PagarFaturaUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final ContasDoUsuario contas;
    private final CompraRepository compraRepository;
    private final FaturaRepository faturaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;
    private final Clock clock;

    public PagarFaturaUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            ContasDoUsuario contas,
            CompraRepository compraRepository,
            FaturaRepository faturaRepository,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario,
            Clock clock) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.contas = contas;
        this.compraRepository = compraRepository;
        this.faturaRepository = faturaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
        this.clock = clock;
    }

    /**
     * @param total o que a pessoa viu na tela, com sinal. É só uma conferência: se uma compra entrou ou saiu desde
     *     então, o pagamento é recusado em vez de sair com outro valor
     */
    public LancamentoDto executar(
            UUID cartaoId,
            YearMonth mes,
            LocalDate data,
            UUID contaId,
            BigDecimal total,
            boolean incluidoNoSaldoInicial) {
        // A trava vem antes de ver se já foi paga: o segundo toque espera o primeiro e encontra a fatura paga
        Cartao cartao = cartoes.buscarTravando(cartaoId);
        Conta conta = contas.buscarAtiva(contaId);
        LocalDate hoje = calendario.hoje();
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        Fatura fatura = compras.faturasCom(cartao, mes).calcular(mes, doCartao, hoje);
        exigirAPagar(fatura);
        if (conta.getTipo() == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException("Uma conta de investimento não pode pagar a fatura.");
        }
        if (total.compareTo(fatura.total()) != 0) {
            throw new RegraDeNegocioException("O total da fatura mudou. Recarregue a página e confira antes de pagar.");
        }
        if (data.isBefore(fatura.datas().fechamento())) {
            throw new RegraDeNegocioException("A data do pagamento não pode ser antes do fechamento da fatura.");
        }
        Lancamento pagamento = Lancamento.criarPagamentoDeFatura(
                cartao.getUserId(),
                conta.getId(),
                fatura.total(),
                data,
                "Pagamento da fatura " + cartao.getNome(),
                incluidoNoSaldoInicial,
                hoje,
                clock);
        FaturaGravada gravada = faturaRepository
                .buscar(cartao.getId(), mes, cartao.getUserId())
                .orElseGet(() -> FaturaGravada.nova(cartao, mes, clock));

        // O lançamento antes: a fatura aponta para ele pela chave estrangeira
        lancamentoRepository.salvar(pagamento);
        faturaRepository.salvar(gravada.comPagamento(pagamento.getId()));
        recalculador.recalcular(conta);
        return LancamentoDto.de(pagamento, null, null);
    }

    private static void exigirAPagar(Fatura fatura) {
        switch (fatura.situacao()) {
            case FECHADA, ATRASADA -> {}
            case PAGA -> throw new RegraDeNegocioException("Esta fatura já foi paga.");
            case ABERTA, FUTURA -> throw new RegraDeNegocioException("Só dá para pagar a fatura depois que ela fecha.");
            case SEM_COBRANCA -> throw new RegraDeNegocioException("Esta fatura não tem nada a pagar.");
        }
    }
}
