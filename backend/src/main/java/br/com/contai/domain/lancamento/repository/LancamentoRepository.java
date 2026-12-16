package br.com.contai.domain.lancamento.repository;

import br.com.contai.domain.lancamento.model.Lancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: lançamento de outro usuário volta vazio (ADR 0010). */
public interface LancamentoRepository {

    Optional<Lancamento> buscarPorId(UUID id, UUID userId);

    /** Inclui o SALDO_INICIAL; é a lista que Conta.calcularSaldoInicial recebe. */
    List<Lancamento> listarPorConta(UUID contaId, UUID userId);

    /** Extrato: lançamentos entre as duas datas, inclusive, por data e depois por ordem de criação. */
    List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId);

    /** As duas linhas de uma transferência. */
    List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId);

    /** As linhas de várias transferências numa consulta só: o extrato usa para achar a outra conta. */
    List<Lancamento> listarPorTransferencias(Collection<UUID> transferenciaIds, UUID userId);

    /**
     * Saldo de cada conta numa consulta só, somando no banco (ADR 0011). Conta sem lançamentos, ou de outro
     * usuário, fica fora do mapa.
     */
    Map<UUID, BigDecimal> calcularSaldos(Collection<UUID> contaIds, UUID userId);

    boolean existeAlemDoSaldoInicial(UUID contaId, UUID userId);

    void salvar(Lancamento lancamento);

    void excluir(Lancamento lancamento);

    void excluirPorConta(UUID contaId, UUID userId);
}
