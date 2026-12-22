package br.com.contai.application.fatura.usecase;

import br.com.contai.application.fatura.dto.CompraPaga;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Os itens das faturas pagas num mês: é neles, e não no pagamento, que estão as categorias do gasto no cartão (ADR
 * 0027). O mês é o da data do pagamento: a fatura de janeiro paga em 02/02 conta em fevereiro. Inclui cartões
 * arquivados, para o total de um mês antigo não mudar.
 *
 * <p>Um pagamento também quita as faturas sem cobrança logo antes da paga, e os itens delas entram junto. Sem isso, com
 * um crédito abatido, a soma por categoria não fecharia com o que saiu da conta (ADR 0028).
 *
 * <p>São cinco consultas, para qualquer número de faturas.
 */
@Component
public class ComprasPagas {

    private final LancamentoRepository lancamentoRepository;
    private final FaturaRepository faturaRepository;
    private final CompraRepository compraRepository;
    private final CartaoRepository cartaoRepository;

    public ComprasPagas(
            LancamentoRepository lancamentoRepository,
            FaturaRepository faturaRepository,
            CompraRepository compraRepository,
            CartaoRepository cartaoRepository) {
        this.lancamentoRepository = lancamentoRepository;
        this.faturaRepository = faturaRepository;
        this.compraRepository = compraRepository;
        this.cartaoRepository = cartaoRepository;
    }

    public List<CompraPaga> noMes(YearMonth mes, UUID userId) {
        List<Lancamento> doMes = lancamentoRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId);
        Map<UUID, Lancamento> pagamentos = doMes.stream()
                .filter(l -> l.getTipo() == TipoLancamento.PAGAMENTO_FATURA)
                .collect(Collectors.toMap(Lancamento::getId, Function.identity()));
        List<FaturaGravada> pagasNoMes = faturaRepository.listarPorPagamentos(pagamentos.keySet(), userId);
        Set<UUID> ids = pagasNoMes.stream().map(FaturaGravada::cartaoId).collect(Collectors.toSet());
        // Todas as gravadas do cartão, e não só as do mês: uma paga antes separa o que cada pagamento quitou
        Map<UUID, List<FaturaGravada>> gravadas = faturaRepository.listarPorCartoes(ids, userId).stream()
                .collect(Collectors.groupingBy(FaturaGravada::cartaoId));
        Map<UUID, List<Compra>> compras = compraRepository.listarPorCartoes(ids, userId).stream()
                .collect(Collectors.groupingBy(Compra::getCartaoId));

        List<CompraPaga> pagas = new ArrayList<>();
        for (Cartao cartao : cartaoRepository.buscarPorIds(ids, userId)) {
            List<Compra> doCartao = compras.getOrDefault(cartao.getId(), List.of());
            Map<YearMonth, YearMonth> quitadas =
                    FaturasDoCartao.de(cartao, gravadas.get(cartao.getId())).quitadas(doCartao);
            for (FaturaGravada paga : pagasNoMes) {
                if (!paga.cartaoId().equals(cartao.getId())) {
                    continue;
                }
                Lancamento pagamento = pagamentos.get(paga.lancamentoId());
                pagas.addAll(itens(paga.mesReferencia(), doCartao, pagamento));
                quitadas.forEach((quitada, naPaga) -> {
                    if (naPaga.equals(paga.mesReferencia())) {
                        pagas.addAll(itens(quitada, doCartao, pagamento));
                    }
                });
            }
        }
        return pagas;
    }

    private static List<CompraPaga> itens(YearMonth mesFatura, List<Compra> compras, Lancamento pagamento) {
        return compras.stream()
                .filter(compra -> compra.temParcelaEm(mesFatura))
                .map(compra -> new CompraPaga(compra, compra.parcelaEm(mesFatura), mesFatura, pagamento))
                .toList();
    }
}
