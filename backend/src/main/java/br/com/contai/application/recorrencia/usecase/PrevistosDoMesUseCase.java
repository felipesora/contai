package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.recorrencia.dto.PrevistoDto;
import br.com.contai.application.recorrencia.dto.PrevistosDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.recorrencia.model.CalculadoraDePrevistos;
import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.recorrencia.model.Previstos;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atrasados de qualquer mês e o resto do mês pedido (ADR 0026). Oito consultas por chamada, para qualquer número de
 * itens: recorrências, ocorrências, lançamentos e compras do mês, contas, cartões, faturas gravadas e categorias.
 */
@Service
@Transactional(readOnly = true)
public class PrevistosDoMesUseCase {

    private final RecorrenciaRepository recorrenciaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CompraRepository compraRepository;
    private final ContaRepository contaRepository;
    private final CartaoRepository cartaoRepository;
    private final FaturaRepository faturaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public PrevistosDoMesUseCase(
            RecorrenciaRepository recorrenciaRepository,
            OcorrenciaRepository ocorrenciaRepository,
            LancamentoRepository lancamentoRepository,
            CompraRepository compraRepository,
            ContaRepository contaRepository,
            CartaoRepository cartaoRepository,
            FaturaRepository faturaRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser,
            Calendario calendario) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.compraRepository = compraRepository;
        this.contaRepository = contaRepository;
        this.cartaoRepository = cartaoRepository;
        this.faturaRepository = faturaRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    public PrevistosDto executar(YearMonth mes) {
        UUID userId = currentUser.id();
        List<Compra> comprasDoMes = compraRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId);
        Previstos previstos = CalculadoraDePrevistos.calcular(
                recorrenciaRepository.listarTodas(userId),
                ocorrenciaRepository.listarPorUsuario(userId),
                lancamentoRepository.listarPorPeriodo(mes.atDay(1), mes.atEndOfMonth(), userId),
                comprasDoMes,
                mes,
                calendario.hoje());

        List<Previsto> todos = Stream.concat(previstos.atrasados().stream(), previstos.doMes().stream())
                .toList();
        Set<UUID> idsDeContas = ids(todos, Previsto::contaId);
        Set<UUID> idsDeCartoes = ids(todos, Previsto::cartaoId);
        Set<UUID> idsDeCategorias = ids(todos, Previsto::categoriaId);
        Map<UUID, Conta> contas = contaRepository.buscarPorIds(idsDeContas, userId).stream()
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        Map<UUID, Cartao> cartoes = cartaoRepository.buscarPorIds(idsDeCartoes, userId).stream()
                .collect(Collectors.toMap(Cartao::getId, Function.identity()));
        Map<UUID, Categoria> categorias = categoriaRepository.buscarPorIds(idsDeCategorias, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));
        Map<UUID, CicloDoCartao> ciclos = ciclos(cartoes, userId);
        Map<UUID, YearMonth> faturaPorCompra =
                comprasDoMes.stream().collect(Collectors.toMap(Compra::getId, Compra::getPrimeiraFatura));

        Function<Previsto, PrevistoDto> paraDto = p -> PrevistoDto.de(
                p,
                contas.get(p.contaId()),
                cartoes.get(p.cartaoId()),
                categorias.get(p.categoriaId()),
                faturaPrevista(p, ciclos, faturaPorCompra));
        return new PrevistosDto(
                previstos.atrasados().stream().map(paraDto).toList(),
                previstos.doMes().stream().map(paraDto).toList());
    }

    private static Set<UUID> ids(List<Previsto> previstos, Function<Previsto, UUID> id) {
        return previstos.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** Com os ajustes de datas de cada cartão, que podem mudar a fatura de um dia. */
    private Map<UUID, CicloDoCartao> ciclos(Map<UUID, Cartao> cartoes, UUID userId) {
        List<FaturaGravada> linhas = faturaRepository.listarPorCartoes(cartoes.keySet(), userId);
        Map<UUID, List<FaturaGravada>> gravadas =
                linhas.stream().collect(Collectors.groupingBy(FaturaGravada::cartaoId));
        Map<UUID, CicloDoCartao> ciclos = new HashMap<>();
        for (Cartao cartao : cartoes.values()) {
            List<FaturaGravada> dele = gravadas.getOrDefault(cartao.getId(), List.of());
            ciclos.put(cartao.getId(), FaturasDoCartao.de(cartao, dele).ciclo());
        }
        return ciclos;
    }

    private static YearMonth faturaPrevista(
            Previsto previsto, Map<UUID, CicloDoCartao> ciclos, Map<UUID, YearMonth> faturaPorCompra) {
        if (previsto.cartaoId() == null) {
            return null;
        }
        if (previsto.compraId() != null) {
            return faturaPorCompra.get(previsto.compraId());
        }
        return ciclos.get(previsto.cartaoId()).faturaDe(previsto.data());
    }
}
