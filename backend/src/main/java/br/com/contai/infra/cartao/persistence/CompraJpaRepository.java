package br.com.contai.infra.cartao.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela compra. Só o CompraRepositoryAdapter usa. */
interface CompraJpaRepository extends JpaRepository<CompraEntity, UUID> {

    Optional<CompraEntity> findByIdAndUserId(UUID id, UUID userId);

    @Query("SELECT c.cartaoId FROM CompraEntity c WHERE c.id = :id AND c.userId = :userId")
    Optional<UUID> buscarCartaoId(@Param("id") UUID id, @Param("userId") UUID userId);

    List<CompraEntity> findByCartaoIdAndUserId(UUID cartaoId, UUID userId);

    List<CompraEntity> findByCartaoIdInAndUserId(Collection<UUID> cartaoIds, UUID userId);

    List<CompraEntity> findByUserIdAndDataBetween(UUID userId, LocalDate inicio, LocalDate fim);

    boolean existsByCartaoIdAndUserId(UUID cartaoId, UUID userId);

    boolean existsByCategoriaIdAndUserId(UUID categoriaId, UUID userId);
}
