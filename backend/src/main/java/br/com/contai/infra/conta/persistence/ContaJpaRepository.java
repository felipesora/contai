package br.com.contai.infra.conta.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data da tabela conta. Só o ContaRepositoryAdapter usa. */
interface ContaJpaRepository extends JpaRepository<ContaEntity, UUID> {

    Optional<ContaEntity> findByIdAndUserId(UUID id, UUID userId);

    List<ContaEntity> findByUserIdAndArquivadaFalseOrderByNomeAsc(UUID userId);

    List<ContaEntity> findByUserIdAndArquivadaTrueOrderByNomeAsc(UUID userId);

    List<ContaEntity> findByIdInAndUserId(Collection<UUID> ids, UUID userId);
}
