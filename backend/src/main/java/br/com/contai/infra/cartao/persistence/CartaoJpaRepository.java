package br.com.contai.infra.cartao.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela cartao. Só o CartaoRepositoryAdapter usa. */
interface CartaoJpaRepository extends JpaRepository<CartaoEntity, UUID> {

    Optional<CartaoEntity> findByIdAndUserId(UUID id, UUID userId);

    /** SELECT ... FOR UPDATE: a linha fica travada até o fim da transação de quem chamou. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CartaoEntity c WHERE c.id = :id AND c.userId = :userId")
    Optional<CartaoEntity> buscarPorIdTravando(@Param("id") UUID id, @Param("userId") UUID userId);

    List<CartaoEntity> findByUserIdAndArquivadoFalseOrderByNomeAsc(UUID userId);

    List<CartaoEntity> findByUserIdAndArquivadoTrueOrderByNomeAsc(UUID userId);

    List<CartaoEntity> findByIdInAndUserId(Collection<UUID> ids, UUID userId);

    boolean existsByContaIdAndUserId(UUID contaId, UUID userId);
}
