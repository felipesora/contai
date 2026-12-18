package br.com.contai.application.categoria.usecase;

import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.categoria.dto.TotalDoMesDto.CategoriaDoTotal;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.TotalPorCategoria;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quanto entrou e saiu em cada categoria no mês, somando no banco (ADR 0011). Categoria sem lançamento no mês não
 * vem; "Sem categoria" vem uma vez por tipo, se tiver lançamento. Ordem: despesas e depois receitas, por nome,
 * com "Sem categoria" por último em cada tipo.
 */
@Service
@Transactional(readOnly = true)
public class TotaisDoMesUseCase {

    private final LancamentoRepository lancamentoRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public TotaisDoMesUseCase(
            LancamentoRepository lancamentoRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser) {
        this.lancamentoRepository = lancamentoRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    public List<TotalDoMesDto> executar(YearMonth mes) {
        UUID userId = currentUser.id();
        List<TotalPorCategoria> totais =
                lancamentoRepository.somarPorCategoria(mes.atDay(1), mes.atEndOfMonth(), userId);
        // Uma consulta para todos os nomes, arquivadas incluídas
        Map<UUID, Categoria> categoriaPorId = categoriaRepository
                .buscarPorIds(
                        totais.stream()
                                .map(TotalPorCategoria::categoriaId)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toSet()),
                        userId)
                .stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));

        return totais.stream()
                .map(t -> new TotalDoMesDto(
                        t.categoriaId() == null ? null : CategoriaDoTotal.de(categoriaPorId.get(t.categoriaId())),
                        TipoCategoria.valueOf(t.tipo().name()),
                        t.total()))
                .sorted(Comparator.comparing((TotalDoMesDto t) -> t.tipo().name())
                        .thenComparing(t -> t.categoria() == null ? 1 : 0)
                        .thenComparing(
                                t -> t.categoria() == null ? "" : t.categoria().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
