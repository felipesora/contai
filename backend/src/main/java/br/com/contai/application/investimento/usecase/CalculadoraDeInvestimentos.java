package br.com.contai.application.investimento.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Calcula vários produtos de uma vez, em duas consultas para qualquer quantidade: lançamentos e valores informados. */
@Component
public class CalculadoraDeInvestimentos {

    private final LancamentoRepository lancamentoRepository;
    private final ValorInformadoRepository valorRepository;

    public CalculadoraDeInvestimentos(
            LancamentoRepository lancamentoRepository, ValorInformadoRepository valorRepository) {
        this.lancamentoRepository = lancamentoRepository;
        this.valorRepository = valorRepository;
    }

    /** Um cálculo para cada produto recebido, pelo id. */
    public Map<UUID, CalculoDoProduto> calcular(Collection<Conta> produtos, UUID userId) {
        List<UUID> ids = produtos.stream().map(Conta::getId).toList();
        Map<UUID, List<Lancamento>> lancamentos = lancamentoRepository.listarPorContas(ids, userId).stream()
                .collect(Collectors.groupingBy(Lancamento::getContaId));
        Map<UUID, List<ValorInformado>> valores = valorRepository.listarPorContas(ids, userId).stream()
                .collect(Collectors.groupingBy(ValorInformado::contaId));
        return ids.stream()
                .collect(Collectors.toMap(
                        Function.identity(),
                        id -> new CalculoDoProduto(
                                lancamentos.getOrDefault(id, List.of()), valores.getOrDefault(id, List.of()))));
    }
}
