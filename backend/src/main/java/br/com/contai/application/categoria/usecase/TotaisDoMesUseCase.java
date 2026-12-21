package br.com.contai.application.categoria.usecase;

import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.categoria.dto.TotalDoMesDto.CategoriaDoTotal;
import br.com.contai.application.fatura.dto.CompraPaga;
import br.com.contai.application.fatura.usecase.ComprasPagas;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.TotalPorCategoria;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quanto entrou e saiu em cada categoria no mês. Os lançamentos são somados no banco (ADR 0011). As compras do cartão
 * entram na categoria delas, no mês em que a fatura foi paga, e o pagamento da fatura não entra (ADR 0027): a soma das
 * despesas fecha com o que saiu das contas. Categoria sem nada no mês não vem; "Sem categoria" vem uma vez por tipo, se
 * tiver algo. Ordem: despesas e depois receitas, por nome, com "Sem categoria" por último em cada tipo.
 */
@Service
@Transactional(readOnly = true)
public class TotaisDoMesUseCase {

    private final LancamentoRepository lancamentoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ComprasPagas comprasPagas;
    private final CurrentUser currentUser;

    public TotaisDoMesUseCase(
            LancamentoRepository lancamentoRepository,
            CategoriaRepository categoriaRepository,
            ComprasPagas comprasPagas,
            CurrentUser currentUser) {
        this.lancamentoRepository = lancamentoRepository;
        this.categoriaRepository = categoriaRepository;
        this.comprasPagas = comprasPagas;
        this.currentUser = currentUser;
    }

    public List<TotalDoMesDto> executar(YearMonth mes) {
        UUID userId = currentUser.id();
        Map<Chave, BigDecimal> totais = new HashMap<>();
        for (TotalPorCategoria t : lancamentoRepository.somarPorCategoria(mes.atDay(1), mes.atEndOfMonth(), userId)) {
            TipoCategoria tipo = TipoCategoria.valueOf(t.tipo().name());
            totais.merge(new Chave(t.categoriaId(), tipo), t.total(), BigDecimal::add);
        }
        // O estorno também é despesa: ele diminui o gasto, e a categoria pode até ficar positiva
        for (CompraPaga paga : comprasPagas.noMes(mes, userId)) {
            Chave chave = new Chave(paga.compra().getCategoriaId(), TipoCategoria.DESPESA);
            totais.merge(chave, paga.valor(), BigDecimal::add);
        }

        Set<UUID> ids = totais.keySet().stream()
                .map(Chave::categoriaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        // Uma consulta para todos os nomes, arquivadas incluídas
        Map<UUID, Categoria> categorias = categoriaRepository.buscarPorIds(ids, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));
        return totais.entrySet().stream()
                .map(e -> dto(e.getKey(), e.getValue(), categorias))
                .sorted(Comparator.comparing((TotalDoMesDto t) -> t.tipo().name())
                        .thenComparing(t -> t.categoria() == null ? 1 : 0)
                        .thenComparing(
                                t -> t.categoria() == null ? "" : t.categoria().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static TotalDoMesDto dto(Chave chave, BigDecimal total, Map<UUID, Categoria> categorias) {
        UUID id = chave.categoriaId();
        CategoriaDoTotal categoria = id == null ? null : CategoriaDoTotal.de(categorias.get(id));
        return new TotalDoMesDto(categoria, chave.tipo(), total);
    }

    /** {@code categoriaId} nulo é o "Sem categoria" do tipo. */
    private record Chave(UUID categoriaId, TipoCategoria tipo) {}
}
