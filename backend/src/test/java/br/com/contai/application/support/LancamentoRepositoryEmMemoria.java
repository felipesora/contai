package br.com.contai.application.support;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** Guarda e devolve cópias, como um banco. A ordem de inserção faz o papel do criado_em. */
public class LancamentoRepositoryEmMemoria implements LancamentoRepository {

    private final Map<UUID, Lancamento> porId = new LinkedHashMap<>();
    /** Faz o papel do join com a tabela conta em {@link #buscarOutrasContas}. */
    private final ContaRepository contas;

    public LancamentoRepositoryEmMemoria(ContaRepository contas) {
        this.contas = contas;
    }

    @Override
    public Optional<Lancamento> buscarPorId(UUID id, UUID userId) {
        return Optional.ofNullable(porId.get(id))
                .filter(l -> l.getUserId().equals(userId))
                .map(LancamentoRepositoryEmMemoria::copiar);
    }

    @Override
    public List<Lancamento> listarPorConta(UUID contaId, UUID userId) {
        return doUsuario(userId).filter(l -> l.getContaId().equals(contaId)).toList();
    }

    @Override
    public List<Lancamento> listarPorContas(Collection<UUID> contaIds, UUID userId) {
        return doUsuario(userId).filter(l -> contaIds.contains(l.getContaId())).toList();
    }

    @Override
    public List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId) {
        return doUsuario(userId)
                .filter(l -> l.getContaId().equals(contaId))
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .sorted(Comparator.comparing(Lancamento::getData))
                .toList();
    }

    /** Na mesma data e no mesmo criadoEm (o relógio dos testes é parado), o inserido depois vem antes. */
    @Override
    public List<Lancamento> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId) {
        List<Lancamento> doPeriodo = new ArrayList<>(doUsuario(userId)
                .filter(l -> l.getTipo() != TipoLancamento.SALDO_INICIAL)
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .toList());
        Collections.reverse(doPeriodo);
        // sort é estável: o reverse acima garante o desempate pela ordem de inserção, do mais novo para o mais antigo
        doPeriodo.sort(Comparator.comparing(Lancamento::getData)
                .thenComparing(Lancamento::getCriadoEm)
                .reversed());
        return doPeriodo;
    }

    @Override
    public List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId) {
        return doUsuario(userId)
                .filter(l -> transferenciaId.equals(l.getTransferenciaId()))
                .toList();
    }

    @Override
    public List<OutraConta> buscarOutrasContas(Collection<UUID> transferenciaIds, UUID contaId, UUID userId) {
        return doUsuario(userId)
                .filter(l -> l.getTransferenciaId() != null && transferenciaIds.contains(l.getTransferenciaId()))
                .filter(l -> !l.getContaId().equals(contaId))
                .flatMap(l -> contas.buscarPorId(l.getContaId(), userId).stream()
                        .map(c -> new OutraConta(
                                l.getTransferenciaId(),
                                c.getId(),
                                c.getNome(),
                                c.getTipo(),
                                c.isArquivada(),
                                l.isIncluidoNoSaldoInicial())))
                .toList();
    }

    @Override
    public Map<UUID, BigDecimal> calcularSaldos(Collection<UUID> contaIds, UUID userId) {
        Map<UUID, BigDecimal> saldos = new HashMap<>();
        doUsuario(userId)
                .filter(l -> contaIds.contains(l.getContaId()))
                .forEach(l -> saldos.merge(l.getContaId(), l.getValor(), BigDecimal::add));
        return saldos;
    }

    @Override
    public boolean existeAlemDoSaldoInicial(UUID contaId, UUID userId) {
        return listarPorConta(contaId, userId).stream().anyMatch(l -> l.getTipo() != TipoLancamento.SALDO_INICIAL);
    }

    /** Faz o GROUP BY do banco: a chave junta categoria (que pode ser nula) e tipo. */
    @Override
    public List<TotalPorCategoria> somarPorCategoria(LocalDate inicio, LocalDate fim, UUID userId) {
        record Chave(UUID categoriaId, TipoLancamento tipo) {}
        Map<Chave, BigDecimal> somas = new LinkedHashMap<>();
        doUsuario(userId)
                .filter(l -> l.getTipo() == TipoLancamento.RECEITA || l.getTipo() == TipoLancamento.DESPESA)
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .forEach(l -> somas.merge(new Chave(l.getCategoriaId(), l.getTipo()), l.getValor(), BigDecimal::add));
        return somas.entrySet().stream()
                .map(e -> new TotalPorCategoria(
                        e.getKey().categoriaId(), e.getKey().tipo(), e.getValue()))
                .toList();
    }

    @Override
    public List<TotalPorMes> somarPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
        record Chave(YearMonth mes, TipoLancamento tipo) {}
        List<TipoLancamento> tipos =
                List.of(TipoLancamento.RECEITA, TipoLancamento.DESPESA, TipoLancamento.PAGAMENTO_FATURA);
        Map<Chave, BigDecimal> somas = new LinkedHashMap<>();
        doUsuario(userId)
                .filter(l -> tipos.contains(l.getTipo()))
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .forEach(l -> somas.merge(
                        new Chave(YearMonth.from(l.getData()), l.getTipo()), l.getValor(), BigDecimal::add));
        return somas.entrySet().stream()
                .map(e -> new TotalPorMes(e.getKey().mes(), e.getKey().tipo(), e.getValue()))
                .toList();
    }

    /** Faz os joins do banco: a outra linha da transferência e as duas contas. */
    @Override
    public List<EntradasPorMes> somarEntradasDeTransferenciaPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
        record Chave(YearMonth mes, TipoConta origem, TipoConta destino) {}
        Map<Chave, BigDecimal> somas = new LinkedHashMap<>();
        List<Lancamento> doUsuario = doUsuario(userId).toList();
        doUsuario.stream()
                .filter(l -> l.getTipo() == TipoLancamento.TRANSFERENCIA
                        && l.getValor().signum() > 0)
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .forEach(entrada -> doUsuario.stream()
                        .filter(s -> entrada.getTransferenciaId().equals(s.getTransferenciaId()))
                        .filter(s -> !s.getId().equals(entrada.getId()))
                        .forEach(saida -> {
                            Chave chave = new Chave(
                                    YearMonth.from(entrada.getData()),
                                    tipo(saida.getContaId(), userId),
                                    tipo(entrada.getContaId(), userId));
                            somas.merge(chave, entrada.getValor(), BigDecimal::add);
                        }));
        return somas.entrySet().stream()
                .map(e -> new EntradasPorMes(
                        e.getKey().mes(), e.getKey().origem(), e.getKey().destino(), e.getValue()))
                .toList();
    }

    private TipoConta tipo(UUID contaId, UUID userId) {
        return contas.buscarPorId(contaId, userId).map(Conta::getTipo).orElseThrow();
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return doUsuario(userId).anyMatch(l -> Objects.equals(categoriaId, l.getCategoriaId()));
    }

    @Override
    public void salvar(Lancamento lancamento) {
        porId.put(lancamento.getId(), copiar(lancamento));
    }

    @Override
    public void excluir(Lancamento lancamento) {
        porId.remove(lancamento.getId());
    }

    @Override
    public void excluirPorConta(UUID contaId, UUID userId) {
        porId.values()
                .removeIf(l -> l.getContaId().equals(contaId) && l.getUserId().equals(userId));
    }

    /** Tudo o que está guardado, sem filtro de usuário: só para as verificações dos testes. */
    public List<Lancamento> todos() {
        return porId.values().stream()
                .map(LancamentoRepositoryEmMemoria::copiar)
                .toList();
    }

    private Stream<Lancamento> doUsuario(UUID userId) {
        return porId.values().stream()
                .filter(l -> l.getUserId().equals(userId))
                .map(LancamentoRepositoryEmMemoria::copiar);
    }

    private static Lancamento copiar(Lancamento l) {
        return Lancamento.reconstituir(
                l.getId(),
                l.getUserId(),
                l.getContaId(),
                l.getTipo(),
                l.getValor(),
                l.getData(),
                l.getDescricao(),
                l.getTransferenciaId(),
                l.getCategoriaId(),
                l.isIncluidoNoSaldoInicial(),
                l.getCriadoEm());
    }
}
