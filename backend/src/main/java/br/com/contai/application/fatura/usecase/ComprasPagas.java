package br.com.contai.application.fatura.usecase;

import br.com.contai.application.fatura.dto.CompraPaga;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.fatura.model.FaturaGravada;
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
 * arquivados, para o total de um mês antigo não mudar. São três consultas, para qualquer número de faturas.
 */
@Component
public class ComprasPagas {

    private final LancamentoRepository lancamentoRepository;
    private final FaturaRepository faturaRepository;
    private final CompraRepository compraRepository;

    public ComprasPagas(
            LancamentoRepository lancamentoRepository,
            FaturaRepository faturaRepository,
            CompraRepository compraRepository) {
        this.lancamentoRepository = lancamentoRepository;
        this.faturaRepository = faturaRepository;
        this.compraRepository = compraRepository;
    }

    public List<CompraPaga> noMes(YearMonth mes, UUID userId) {
        List<Lancamento> doMes = lancamentoRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId);
        Map<UUID, Lancamento> pagamentos = doMes.stream()
                .filter(l -> l.getTipo() == TipoLancamento.PAGAMENTO_FATURA)
                .collect(Collectors.toMap(Lancamento::getId, Function.identity()));
        List<FaturaGravada> faturas = faturaRepository.listarPorPagamentos(pagamentos.keySet(), userId);
        Set<UUID> cartoes = faturas.stream().map(FaturaGravada::cartaoId).collect(Collectors.toSet());
        List<Compra> compras = compraRepository.listarPorCartoes(cartoes, userId);

        List<CompraPaga> pagas = new ArrayList<>();
        for (FaturaGravada fatura : faturas) {
            YearMonth mesFatura = fatura.mesReferencia();
            for (Compra compra : compras) {
                if (compra.getCartaoId().equals(fatura.cartaoId()) && compra.temParcelaEm(mesFatura)) {
                    Lancamento pagamento = pagamentos.get(fatura.lancamentoId());
                    pagas.add(new CompraPaga(compra, compra.parcelaEm(mesFatura), mesFatura, pagamento));
                }
            }
        }
        return pagas;
    }
}
