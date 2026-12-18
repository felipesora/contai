package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.application.recorrencia.dto.PrevistosDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.model.CalculadoraDePrevistos;
import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.recorrencia.model.Previstos;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atrasados de qualquer mês e o resto do mês pedido (ADR 0026). Cinco consultas por chamada: recorrências,
 * ocorrências, lançamentos do mês, contas e categorias.
 */
@Service
@Transactional(readOnly = true)
public class PrevistosDoMesUseCase {

    private final RecorrenciaRepository recorrenciaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public PrevistosDoMesUseCase(
            RecorrenciaRepository recorrenciaRepository,
            OcorrenciaRepository ocorrenciaRepository,
            LancamentoRepository lancamentoRepository,
            ContaRepository contaRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser,
            Calendario calendario) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.contaRepository = contaRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    public PrevistosDto executar(YearMonth mes) {
        UUID userId = currentUser.id();
        Previstos previstos = CalculadoraDePrevistos.calcular(
                recorrenciaRepository.listarTodas(userId),
                ocorrenciaRepository.listarPorUsuario(userId),
                lancamentoRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId),
                mes,
                calendario.hoje());

        List<Previsto> todos = Stream.concat(previstos.atrasados().stream(), previstos.doMes().stream())
                .toList();
        List<UUID> idsDeContas =
                todos.stream().map(Previsto::contaId).distinct().toList();
        List<UUID> idsDeCategorias = todos.stream()
                .map(Previsto::categoriaId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<UUID, Conta> contas = contaRepository.buscarPorIds(idsDeContas, userId).stream()
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        Map<UUID, Categoria> categorias = categoriaRepository.buscarPorIds(idsDeCategorias, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));

        Function<Previsto, PrevistoDto> paraDto =
                p -> PrevistoDto.de(p, contas.get(p.contaId()), categorias.get(p.categoriaId()));
        return new PrevistosDto(
                previstos.atrasados().stream().map(paraDto).toList(),
                previstos.doMes().stream().map(paraDto).toList());
    }
}
