package br.com.contai.application.painel.usecase;

import br.com.contai.application.categoria.dto.TotalDoMesDto;
import br.com.contai.application.categoria.usecase.TotaisDoMesUseCase;
import br.com.contai.application.painel.dto.GastoDaCategoriaDto;
import br.com.contai.application.painel.dto.GastoDaCategoriaDto.CategoriaDoGasto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.painel.model.GastosPrevistos;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
 * Gasto de cada categoria no mês, já pago e ainda previsto, para o segundo gráfico do painel (issue #185, ADR 0028).
 *
 * <p>O pago são as despesas de {@link TotaisDoMesUseCase}, o mesmo número de {@code GET /api/categorias/totais}: a
 * compra do cartão entra quando a fatura é paga, e o pagamento não entra. O previsto vem de
 * {@link CompromissosPendentes}, e uma compra é prevista até a fatura ser paga, e só então paga: nunca as duas.
 */
@Service
@Transactional(readOnly = true)
public class GastosPorCategoriaUseCase {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final TotaisDoMesUseCase totais;
    private final CompromissosPendentes compromissos;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public GastosPorCategoriaUseCase(
            TotaisDoMesUseCase totais,
            CompromissosPendentes compromissos,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser,
            Calendario calendario) {
        this.totais = totais;
        this.compromissos = compromissos;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    /** Só categorias com algum valor, da maior soma para a menor; arquivadas entram. */
    public List<GastoDaCategoriaDto> executar(YearMonth mes) {
        LocalDate hoje = calendario.hoje();
        if (mes.isAfter(YearMonth.from(hoje).plusMonths(SaldosDoPainelUseCase.MESES_A_FRENTE))) {
            throw new RegraDeNegocioException(
                    "Escolha um mês até " + SaldosDoPainelUseCase.MESES_A_FRENTE + " meses à frente.");
        }

        Map<UUID, BigDecimal> pagos = new HashMap<>();
        for (TotalDoMesDto total : totais.executar(mes)) {
            if (total.tipo() == TipoCategoria.DESPESA) {
                UUID id = total.categoria() == null ? null : total.categoria().id();
                pagos.merge(id, total.total(), BigDecimal::add);
            }
        }
        Map<UUID, BigDecimal> previstos = GastosPrevistos.doMes(compromissos.ate(mes.atEndOfMonth(), hoje), mes);

        Set<UUID> chaves = new HashSet<>(pagos.keySet());
        chaves.addAll(previstos.keySet());
        Set<UUID> ids = chaves.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, Categoria> categorias = ids.isEmpty()
                ? Map.of()
                : categoriaRepository.buscarPorIds(ids, currentUser.id()).stream()
                        .collect(Collectors.toMap(Categoria::getId, Function.identity()));

        return chaves.stream()
                .map(id -> new GastoDaCategoriaDto(
                        id == null ? null : CategoriaDoGasto.de(categorias.get(id)),
                        positivo(pagos.get(id)),
                        positivo(previstos.get(id))))
                .filter(g -> g.pago().signum() != 0 || g.previsto().signum() != 0)
                .sorted(Comparator.comparing(GastoDaCategoriaDto::total)
                        .reversed()
                        .thenComparing(g -> g.categoria() == null ? 1 : 0)
                        .thenComparing(
                                g -> g.categoria() == null ? "" : g.categoria().nome(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Despesa vem negativa dos outros módulos; o gráfico compara tamanhos, então vai positiva. */
    private static BigDecimal positivo(BigDecimal despesa) {
        return despesa == null ? ZERO : despesa.negate().setScale(2);
    }
}
