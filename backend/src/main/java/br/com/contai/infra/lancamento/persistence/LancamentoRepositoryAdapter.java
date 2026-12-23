package br.com.contai.infra.lancamento.persistence;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.infra.lancamento.persistence.LancamentoJpaRepository.SaldoDaConta;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class LancamentoRepositoryAdapter implements LancamentoRepository {

    private final LancamentoJpaRepository jpa;

    LancamentoRepositoryAdapter(LancamentoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Lancamento> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(LancamentoEntity::paraDominio);
    }

    @Override
    public List<Lancamento> listarPorConta(UUID contaId, UUID userId) {
        return paraDominio(jpa.findByContaIdAndUserId(contaId, userId));
    }

    @Override
    public List<Lancamento> listarPorContas(Collection<UUID> contaIds, UUID userId) {
        if (contaIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return paraDominio(jpa.findByContaIdInAndUserId(contaIds, userId));
    }

    @Override
    public List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId) {
        return paraDominio(
                jpa.findByContaIdAndUserIdAndDataBetweenOrderByDataAscCriadoEmAsc(contaId, userId, inicio, fim));
    }

    // Sem join com conta: lançamento de conta arquivada também entra
    @Override
    public List<Lancamento> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId) {
        return paraDominio(jpa.findByUserIdAndTipoNotAndDataBetweenOrderByDataDescCriadoEmDesc(
                userId, TipoLancamento.SALDO_INICIAL, inicio, fim));
    }

    @Override
    public List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId) {
        return paraDominio(jpa.findByTransferenciaIdAndUserId(transferenciaId, userId));
    }

    @Override
    public List<OutraConta> buscarOutrasContas(Collection<UUID> transferenciaIds, UUID contaId, UUID userId) {
        if (transferenciaIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.buscarOutrasContas(transferenciaIds, contaId, userId).stream()
                .map(o -> new OutraConta(
                        o.getTransferenciaId(),
                        o.getContaId(),
                        o.getNome(),
                        o.getTipo(),
                        o.isArquivada(),
                        o.isIncluidoNoSaldoInicial()))
                .toList();
    }

    @Override
    public Map<UUID, BigDecimal> calcularSaldos(Collection<UUID> contaIds, UUID userId) {
        if (contaIds.isEmpty()) {
            return Map.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.somarPorConta(contaIds, userId).stream()
                .collect(Collectors.toMap(SaldoDaConta::getContaId, SaldoDaConta::getSaldo));
    }

    @Override
    public boolean existeAlemDoSaldoInicial(UUID contaId, UUID userId) {
        return jpa.existsByContaIdAndUserIdAndTipoNot(contaId, userId, TipoLancamento.SALDO_INICIAL);
    }

    @Override
    public List<TotalPorCategoria> somarPorCategoria(LocalDate inicio, LocalDate fim, UUID userId) {
        return jpa
                .somarPorCategoria(userId, List.of(TipoLancamento.RECEITA, TipoLancamento.DESPESA), inicio, fim)
                .stream()
                .map(t -> new TotalPorCategoria(t.getCategoriaId(), t.getTipo(), t.getTotal()))
                .toList();
    }

    @Override
    public List<TotalPorMes> somarPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
        List<TipoLancamento> tipos =
                List.of(TipoLancamento.RECEITA, TipoLancamento.DESPESA, TipoLancamento.PAGAMENTO_FATURA);
        return jpa.somarPorMes(userId, tipos, inicio, fim).stream()
                .map(t -> new TotalPorMes(YearMonth.of(t.getAno(), t.getMes()), t.getTipo(), t.getTotal()))
                .toList();
    }

    @Override
    public List<EntradasPorMes> somarEntradasDeTransferenciaPorMes(LocalDate inicio, LocalDate fim, UUID userId) {
        return jpa.somarEntradasDeTransferenciaPorMes(userId, inicio, fim).stream()
                .map(e -> new EntradasPorMes(
                        YearMonth.of(e.getAno(), e.getMes()), e.getOrigem(), e.getDestino(), e.getTotal()))
                .toList();
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return jpa.existsByCategoriaIdAndUserId(categoriaId, userId);
    }

    @Override
    public void salvar(Lancamento lancamento) {
        jpa.save(LancamentoEntity.de(lancamento));
    }

    @Override
    public void excluir(Lancamento lancamento) {
        jpa.deleteById(lancamento.getId());
    }

    // Delete derivado do Spring Data precisa de transação; entra na do caso de uso, se houver
    @Override
    @Transactional
    public void excluirPorConta(UUID contaId, UUID userId) {
        jpa.deleteByContaIdAndUserId(contaId, userId);
    }

    private static List<Lancamento> paraDominio(List<LancamentoEntity> entidades) {
        return entidades.stream().map(LancamentoEntity::paraDominio).toList();
    }
}
