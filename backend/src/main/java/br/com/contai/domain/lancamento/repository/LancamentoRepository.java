package br.com.contai.domain.lancamento.repository;

import br.com.contai.domain.lancamento.model.Lancamento;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: lançamento de outro usuário volta vazio (ADR 0010). */
public interface LancamentoRepository {

    Optional<Lancamento> buscarPorId(UUID id, UUID userId);

    /** Inclui o SALDO_INICIAL; é a lista que Conta.calcularSaldoInicial recebe. */
    List<Lancamento> listarPorConta(UUID contaId, UUID userId);

    Optional<Lancamento> buscarSaldoInicial(UUID contaId, UUID userId);

    /** As duas linhas de uma transferência. */
    List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId);

    /** SUM(valor) feito no banco (ADR 0011); conta sem lançamentos tem saldo zero. */
    BigDecimal calcularSaldo(UUID contaId, UUID userId);

    void salvar(Lancamento lancamento);

    void excluir(Lancamento lancamento);
}
