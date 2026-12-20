package br.com.contai.domain.fatura.repository;

import br.com.contai.domain.fatura.model.FaturaGravada;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId (ADR 0010). */
public interface FaturaRepository {

    /** Só as que a pessoa pagou ou ajustou; as outras não têm linha. */
    List<FaturaGravada> listarPorCartao(UUID cartaoId, UUID userId);

    /** Como o {@link #listarPorCartao}, de vários cartões numa consulta só. */
    List<FaturaGravada> listarPorCartoes(Collection<UUID> cartaoIds, UUID userId);

    Optional<FaturaGravada> buscar(UUID cartaoId, YearMonth mesReferencia, UUID userId);

    /** As faturas que esses lançamentos pagaram. */
    List<FaturaGravada> listarPorPagamentos(Collection<UUID> lancamentoIds, UUID userId);

    void salvar(FaturaGravada fatura);
}
