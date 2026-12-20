package br.com.contai.infra.cartao.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela cartao. Só os adapters deste pacote usam. */
interface CartaoJpaRepository extends JpaRepository<CartaoEntity, UUID> {

    Optional<CartaoEntity> findByIdAndUserId(UUID id, UUID userId);

    List<CartaoEntity> findByUserIdAndArquivadoFalseOrderByNomeAsc(UUID userId);

    List<CartaoEntity> findByUserIdAndArquivadoTrueOrderByNomeAsc(UUID userId);

    boolean existsByContaIdAndUserId(UUID contaId, UUID userId);

    /** Em SQL porque a entidade de compra só nasce na issue #175. */
    @Query(
            value = "SELECT EXISTS (SELECT 1 FROM compra WHERE cartao_id = :cartaoId AND user_id = :userId)",
            nativeQuery = true)
    boolean temCompras(@Param("cartaoId") UUID cartaoId, @Param("userId") UUID userId);
}
