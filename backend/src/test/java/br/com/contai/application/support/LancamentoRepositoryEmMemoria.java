package br.com.contai.application.support;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/** Guarda e devolve cópias, como um banco. A ordem de inserção faz o papel do criado_em. */
public class LancamentoRepositoryEmMemoria implements LancamentoRepository {

    private final Map<UUID, Lancamento> porId = new LinkedHashMap<>();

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
    public List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId) {
        return doUsuario(userId)
                .filter(l -> l.getContaId().equals(contaId))
                .filter(l -> !l.getData().isBefore(inicio) && !l.getData().isAfter(fim))
                .sorted(Comparator.comparing(Lancamento::getData))
                .toList();
    }

    @Override
    public List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId) {
        return doUsuario(userId)
                .filter(l -> transferenciaId.equals(l.getTransferenciaId()))
                .toList();
    }

    @Override
    public List<Lancamento> listarPorTransferencias(Collection<UUID> transferenciaIds, UUID userId) {
        return doUsuario(userId)
                .filter(l -> l.getTransferenciaId() != null && transferenciaIds.contains(l.getTransferenciaId()))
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
                l.isIncluidoNoSaldoInicial(),
                l.getCriadoEm());
    }
}
