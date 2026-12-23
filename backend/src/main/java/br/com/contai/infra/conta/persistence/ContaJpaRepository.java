package br.com.contai.infra.conta.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela conta. Só o ContaRepositoryAdapter usa. */
interface ContaJpaRepository extends JpaRepository<ContaEntity, UUID> {

    Optional<ContaEntity> findByIdAndUserId(UUID id, UUID userId);

    /** SELECT ... FOR UPDATE: a linha fica travada até o fim da transação de quem chamou. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ContaEntity c WHERE c.id = :id AND c.userId = :userId AND c.tipo = 'INVESTIMENTO'")
    Optional<ContaEntity> buscarInvestimentoTravando(@Param("id") UUID id, @Param("userId") UUID userId);

    List<ContaEntity> findByUserIdAndArquivadaFalseOrderByNomeAsc(UUID userId);

    List<ContaEntity> findByUserIdAndArquivadaTrueOrderByNomeAsc(UUID userId);

    List<ContaEntity> findByIdInAndUserId(Collection<UUID> ids, UUID userId);
}
