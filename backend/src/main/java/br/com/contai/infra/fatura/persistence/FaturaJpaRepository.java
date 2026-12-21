package br.com.contai.infra.fatura.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data da tabela fatura. Só o FaturaRepositoryAdapter usa. */
interface FaturaJpaRepository extends JpaRepository<FaturaEntity, UUID> {

    List<FaturaEntity> findByCartaoIdAndUserId(UUID cartaoId, UUID userId);

    List<FaturaEntity> findByCartaoIdInAndUserId(Collection<UUID> cartaoIds, UUID userId);

    List<FaturaEntity> findByLancamentoIdInAndUserId(Collection<UUID> lancamentoIds, UUID userId);

    Optional<FaturaEntity> findByCartaoIdAndMesReferenciaAndUserId(UUID cartaoId, LocalDate mesReferencia, UUID userId);
}
